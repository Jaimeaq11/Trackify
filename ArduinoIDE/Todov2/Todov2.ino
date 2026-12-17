#include <Wire.h>
#include <Preferences.h>
#include <TinyGPSPlus.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>
#include <BLESecurity.h>
#include <esp_gap_ble_api.h>

// --- Pines y Constantes ---
constexpr int GPS_RX = 16, GPS_TX = 17;
constexpr int MPU_SDA = 21, MPU_SCL = 22;
constexpr int MPU_ADDR = 0x68;
constexpr unsigned long INTERVALO_ENVIO_MS = 50;  // 20 envíos por segundo: la aguja de la app se mueve fluida
                                                  // (la app guarda un punto cada 2 s, así que la ruta no crece)
constexpr unsigned long INTERVALO_MAX_INCLINACION_MS = 2000; // Ventana de 2 segundos para pico de inclinación
constexpr int BOTON_BOOT = 0;                          // Botón BOOT de la placa (GPIO0)
constexpr unsigned long PULSACION_RESET_MS = 10000;    // Mantener 10 s = reset de seguridad

// --- UUIDs Bluetooth BLE (Estándar UART) ---
#define SERVICE_UUID      "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_RX "6E400002-B5A3-F393-E0A9-E50E24DCCA9E" // Recibe "C1" o "C2" desde Android
#define CHARACTERISTIC_TX "6E400003-B5A3-F393-E0A9-E50E24DCCA9E" // Envía "lat,lon,vel,inclinacion"

// --- Objetos Globales ---
TinyGPSPlus gps;
HardwareSerial gpsSerial(2);
Preferences memoria;
BLECharacteristic *pTxCharacteristic;
BLEServer *pServer = nullptr;

// --- Variables de Estado ---
bool dispositivoConectado = false;
bool estabaConectado = false; // para detectar la desconexion en loop()
String comandoPendiente = "";
unsigned long ultimoEnvio = 0;
unsigned long ultimoReseteoMax = 0;
float maxInclinacion2s = 0.0f;

// --- Identidad y seguridad del dispositivo ---
String serie = "";          // Últimos 6 caracteres de la MAC (ej. "A1B2C3")
uint32_t pinBle = 0;        // PIN de emparejamiento (6 dígitos), guardado en Flash
unsigned long inicioPulsacionBoot = 0;

// --- Vectores 3D de la moto y filtrado ---
float ux = 0.0f, uy = 0.0f, uz = 1.0f; // Vector Vertical (Arriba)
float rx = 1.0f, ry = 0.0f, rz = 0.0f; // Vector Transversal (Derecha)
float filtAx = 0.0f, filtAy = 0.0f, filtAz = 1.0f;

// =========================================================================
// 1. CALLBACKS BLUETOOTH BLE
// =========================================================================

class ServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer* pServer) override {
    dispositivoConectado = true;
    Serial.println("BLE: Movil conectado.");
  }
  void onDisconnect(BLEServer* pServer) override {
    // No se reanuda el anuncio aqui: dentro del callback la pila BLE aun no ha
    // liberado la conexion y a veces falla en silencio. Se hace en loop().
    dispositivoConectado = false;
    Serial.println("BLE: Movil desconectado.");
  }
};

class RxCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic *pCharacteristic) override {
    String recibido = pCharacteristic->getValue().c_str();
    recibido.trim();
    if (recibido.length() > 0) {
      comandoPendiente = recibido;
    }
  }
};

// =========================================================================
// 2. FUNCIONES DE INICIALIZACIÓN
// =========================================================================

// Serie única a partir de la MAC grabada de fábrica en el chip (eFuse)
String calcularSerie() {
  uint64_t mac = ESP.getEfuseMac();
  char buffer[7];
  snprintf(buffer, sizeof(buffer), "%02X%02X%02X",
           (uint8_t)(mac >> 24), (uint8_t)(mac >> 32), (uint8_t)(mac >> 40));
  return String(buffer);
}

uint32_t generarPin() {
  return 100000 + (esp_random() % 900000); // siempre 6 dígitos
}

// El PIN se genera la primera vez que arranca y se queda en Flash (no cambia al reflashear)
void cargarPin() {
  Preferences seguridad;
  seguridad.begin("trackifyseg", false);
  pinBle = seguridad.getUInt("pin", 0);
  if (pinBle < 100000 || pinBle > 999999) {
    pinBle = generarPin();
    seguridad.putUInt("pin", pinBle);
    Serial.println("SEGURIDAD: PIN nuevo generado.");
  }
  seguridad.end();
}

void mostrarIdentidad() {
  Serial.println("==============================================");
  Serial.printf(" DISPOSITIVO: Trackify-%s\n", serie.c_str());
  Serial.printf(" SERIE: %s   PIN: %06lu\n", serie.c_str(), (unsigned long)pinBle);
  Serial.println(" (Da de alta serie y PIN en /admin/dispositivos)");
  Serial.println("==============================================");
}

void iniciarIMU() {
  Wire.begin(MPU_SDA, MPU_SCL);
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x6B); // Registro de energía
  Wire.write(0);    // Despertar sensor
  byte error = Wire.endTransmission(true);

  if (error == 0) {
    Serial.println("IMU: MPU6050/6500 iniciado en 0x68.");
  } else {
    Serial.println("IMU ERROR: No responde en 0x68. Revisa cables SDA/SCL.");
  }
}

void iniciarGPS() {
  gpsSerial.begin(9600, SERIAL_8N1, GPS_RX, GPS_TX);
  Serial.println("GPS: Puerto UART2 iniciado a 9600 baudios.");
}

void iniciarBLE() {
  String nombre = "Trackify-" + serie;
  BLEDevice::init(nombre.c_str());
  BLEDevice::setMTU(128);

  // Seguridad: emparejamiento con PIN fijo (passkey) y enlace cifrado.
  // Sin el PIN no se puede suscribir a la telemetría ni mandar comandos.
  // (API del core ESP32 3.x, como el ejemplo oficial Server_secure_static_passkey)
  BLESecurity *pSecurity = new BLESecurity();
  pSecurity->setPassKey(true, pinBle);               // PIN fijo de 6 cifras
  pSecurity->setCapability(ESP_IO_CAP_OUT);          // el dispositivo "muestra" el PIN: el móvil lo pide
  pSecurity->setAuthenticationMode(true, true, true); // bonding + MITM + Secure Connections

  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new ServerCallbacks());

  BLEService *pService = pServer->createService(SERVICE_UUID);

  pTxCharacteristic = pService->createCharacteristic(
    CHARACTERISTIC_TX, BLECharacteristic::PROPERTY_NOTIFY
  );
  pTxCharacteristic->setAccessPermissions(ESP_GATT_PERM_READ_ENC_MITM);
  BLE2902 *cccd = new BLE2902();
  // Activar las notificaciones (escribir el CCCD) exige estar emparejado con el PIN
  cccd->setAccessPermissions(ESP_GATT_PERM_READ_ENC_MITM | ESP_GATT_PERM_WRITE_ENC_MITM);
  pTxCharacteristic->addDescriptor(cccd);

  BLECharacteristic *pRxCharacteristic = pService->createCharacteristic(
    CHARACTERISTIC_RX, BLECharacteristic::PROPERTY_WRITE
  );
  pRxCharacteristic->setAccessPermissions(ESP_GATT_PERM_WRITE_ENC_MITM);
  pRxCharacteristic->setCallbacks(new RxCallbacks());

  pService->start();
  pServer->getAdvertising()->start();
  Serial.printf("BLE: Anunciando como %s, esperando a la app...\n", nombre.c_str());
}

void cargarCalibracionFlash() {
  memoria.begin("trackify3d", false);
  ux = memoria.getFloat("ux", 0.0f);
  uy = memoria.getFloat("uy", 0.0f);
  uz = memoria.getFloat("uz", 1.0f);
  rx = memoria.getFloat("rx", 1.0f);
  ry = memoria.getFloat("ry", 0.0f);
  rz = memoria.getFloat("rz", 0.0f);
  Serial.println("MEMORIA: Calibracion 3D cargada.");
}

// =========================================================================
// 3. LECTURA DE SENSORES Y CÁLCULO 3D
// =========================================================================

void leerAcelerometroNormalizado(float &ax, float &ay, float &az) {
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x3B);
  Wire.endTransmission(false);
  Wire.requestFrom(MPU_ADDR, 6, true);

  int16_t rawX = Wire.read() << 8 | Wire.read();
  int16_t rawY = Wire.read() << 8 | Wire.read();
  int16_t rawZ = Wire.read() << 8 | Wire.read();

  float norma = sqrt((float)rawX * rawX + (float)rawY * rawY + (float)rawZ * rawZ);
  if (norma > 0.0f) {
    ax = rawX / norma;
    ay = rawY / norma;
    az = rawZ / norma;
  }
}

void actualizarFiltroIMU() {
  float ax, ay, az;
  leerAcelerometroNormalizado(ax, ay, az);
  filtAx = 0.85f * filtAx + 0.15f * ax;
  filtAy = 0.85f * filtAy + 0.15f * ay;
  filtAz = 0.85f * filtAz + 0.15f * az;
}

float calcularInclinacionMoto() {
  float fuerzaLateral  = (filtAx * rx) + (filtAy * ry) + (filtAz * rz);
  float fuerzaVertical = (filtAx * ux) + (filtAy * uy) + (filtAz * uz);
  return atan2(fuerzaLateral, fuerzaVertical) * 180.0f / PI;
}

void actualizarGPS() {
  while (gpsSerial.available() > 0) {
    gps.encode(gpsSerial.read());
  }
}

// =========================================================================
// 4. CALIBRACIÓN EN 2 PASOS (C1 y C2)
// =========================================================================

void calibrarPaso1_MotoRecta() {
  float sumX = 0, sumY = 0, sumZ = 0;
  for (int i = 0; i < 100; i++) {
    float ax, ay, az;
    leerAcelerometroNormalizado(ax, ay, az);
    sumX += ax; sumY += ay; sumZ += az;
    delay(5);
  }
  float norma = sqrt(sumX * sumX + sumY * sumY + sumZ * sumZ);
  ux = sumX / norma;
  uy = sumY / norma;
  uz = sumZ / norma;

  memoria.putFloat("ux", ux);
  memoria.putFloat("uy", uy);
  memoria.putFloat("uz", uz);

  Serial.println("CALIBRACION [1/2]: Vertical guardada. Inclina a la DERECHA y envia C2.");
  if (dispositivoConectado) {
    pTxCharacteristic->setValue("CAL_OK_1");
    pTxCharacteristic->notify();
  }
}

void calibrarPaso2_InclinarDerecha() {
  float sumX = 0, sumY = 0, sumZ = 0;
  for (int i = 0; i < 100; i++) {
    float ax, ay, az;
    leerAcelerometroNormalizado(ax, ay, az);
    sumX += ax; sumY += ay; sumZ += az;
    delay(5);
  }
  float norma = sqrt(sumX * sumX + sumY * sumY + sumZ * sumZ);
  float gx = sumX / norma, gy = sumY / norma, gz = sumZ / norma;

  // Restar componente vertical para aislar el eje transversal puro
  float dot = (gx * ux) + (gy * uy) + (gz * uz);
  float tx = gx - (dot * ux);
  float ty = gy - (dot * uy);
  float tz = gz - (dot * uz);

  float normaT = sqrt(tx * tx + ty * ty + tz * tz);
  if (normaT < 0.08f) {
    Serial.println("CALIBRACION ERROR: Inclina mas la moto hacia la derecha (>15 deg) y repite C2.");
    if (dispositivoConectado) {
      pTxCharacteristic->setValue("CAL_ERR_2");
      pTxCharacteristic->notify();
    }
    return;
  }

  rx = tx / normaT;
  ry = ty / normaT;
  rz = tz / normaT;

  memoria.putFloat("rx", rx);
  memoria.putFloat("ry", ry);
  memoria.putFloat("rz", rz);

  Serial.println("CALIBRACION [2/2]: Eje transversal guardado en Flash! Lista para rodar.");
  if (dispositivoConectado) {
    pTxCharacteristic->setValue("CAL_OK_2");
    pTxCharacteristic->notify();
  }
}

void procesarComandos() {
  // Permite recibir comandos tanto desde el Monitor Serie como desde la App Android por BLE
  if (Serial.available() > 0) {
    comandoPendiente = Serial.readStringUntil('\n');
    comandoPendiente.trim();
  }

  if (comandoPendiente == "INFO") {
    mostrarIdentidad();
  } else if (comandoPendiente == "C1") {
    calibrarPaso1_MotoRecta();
  } else if (comandoPendiente == "C2") {
    calibrarPaso2_InclinarDerecha();
  }
  comandoPendiente = "";
}

// =========================================================================
// 5. TRANSMISIÓN DE TELEMETRÍA
// =========================================================================

void enviarTelemetria() {
  if (millis() - ultimoEnvio < INTERVALO_ENVIO_MS) return;
  ultimoEnvio = millis();

  float inclinacionActual = calcularInclinacionMoto();
  double latitud    = gps.location.isValid() ? gps.location.lat() : 0.0;
  double longitud   = gps.location.isValid() ? gps.location.lng() : 0.0;
  double velocidad  = gps.speed.isValid()    ? gps.speed.kmph() : 0.0;

  float picoAEnviar = maxInclinacion2s;

  // Reiniciar maxInclinacion2s cada 2000 ms
  if (millis() - ultimoReseteoMax >= INTERVALO_MAX_INCLINACION_MS) {
    ultimoReseteoMax = millis();
    maxInclinacion2s = 0.0f;
  }

  // Formato CSV esperado por Android: "latitud,longitud,velocidad,inclinacionActual,maxInclinacion2s"
  String trama = String(latitud, 6) + "," +
                 String(longitud, 6) + "," +
                 String(velocidad, 1) + "," +
                 String(inclinacionActual, 1) + "," +
                 String(picoAEnviar, 1);

  Serial.printf("CSV -> %s | Sats: %lu | BLE: %s\n",
                trama.c_str(),
                gps.satellites.value(),
                dispositivoConectado ? "CONECTADO" : "ESPERANDO");

  if (dispositivoConectado) {
    pTxCharacteristic->setValue(trama.c_str());
    pTxCharacteristic->notify();
  }
}

// =========================================================================
// 6. RESET DE SEGURIDAD (BOOT 10 s)
// =========================================================================

// Borra los móviles emparejados y genera un PIN nuevo (por ejemplo, al cambiar de dueño).
// Después hay que poner el PIN nuevo en /admin/dispositivos y volver a vincularlo desde la app.
void resetSeguridad() {
  Serial.println("RESET: Borrando emparejamientos y generando PIN nuevo...");
  int num = esp_ble_get_bond_device_num();
  if (num > 0) {
    esp_ble_bond_dev_t *lista = (esp_ble_bond_dev_t *)malloc(sizeof(esp_ble_bond_dev_t) * num);
    if (lista != nullptr) {
      esp_ble_get_bond_device_list(&num, lista);
      for (int i = 0; i < num; i++) esp_ble_remove_bond_device(lista[i].bd_addr);
      free(lista);
    }
  }
  Preferences seguridad;
  seguridad.begin("trackifyseg", false);
  seguridad.putUInt("pin", generarPin());
  seguridad.end();
  Serial.println("RESET: Hecho. Reiniciando...");
  delay(300);
  ESP.restart();
}

void vigilarBotonReset() {
  if (digitalRead(BOTON_BOOT) == LOW) {
    if (inicioPulsacionBoot == 0) inicioPulsacionBoot = millis();
    if (millis() - inicioPulsacionBoot >= PULSACION_RESET_MS) resetSeguridad();
  } else {
    inicioPulsacionBoot = 0;
  }
}

// =========================================================================
// PROGRAMA PRINCIPAL
// =========================================================================

// Tras una desconexion se vuelve a anunciar desde loop() con una pequena pausa
// (patron del ejemplo oficial BLE_uart), para que el movil pueda reconectar.
void gestionarReconexionBLE() {
  if (!dispositivoConectado && estabaConectado) {
    delay(500);
    pServer->startAdvertising();
    Serial.println("BLE: Anunciando de nuevo, listo para reconectar.");
  }
  estabaConectado = dispositivoConectado;
}

void setup() {
  Serial.begin(115200);
  pinMode(BOTON_BOOT, INPUT_PULLUP);
  serie = calcularSerie();
  cargarPin();
  mostrarIdentidad();
  iniciarIMU();
  iniciarGPS();
  cargarCalibracionFlash();
  iniciarBLE();
  leerAcelerometroNormalizado(filtAx, filtAy, filtAz);
}

void loop() {
  actualizarGPS();
  actualizarFiltroIMU();

  // Acumular el pico máximo de inclinación en la ventana activa (conservando su signo)
  float inclinacionLectura = calcularInclinacionMoto();
  if (abs(inclinacionLectura) > abs(maxInclinacion2s)) {
    maxInclinacion2s = inclinacionLectura;
  }

  gestionarReconexionBLE();
  vigilarBotonReset();
  procesarComandos();
  enviarTelemetria();
}