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
constexpr unsigned long INTERVALO_IMU_MS = 20;    // IMU a 50 lecturas/s, como el móvil: así los filtros valen igual

// --- Tumbada con giróscopo (la misma fórmula que el modo móvil, CalculoTumbada.kt) ---
constexpr float G = 9.81f;
constexpr float VELOCIDAD_MIN_MS = 2.8f;          // por debajo de ~10 km/h la tumbada vale 0 (manda el ruido)
constexpr float PARADO_MS = 1.0f / 3.6f;          // por debajo de 1 km/h se considera parado
constexpr unsigned long PARADO_MIN_MS = 2000;     // parado al menos 2 s para medir el error del giróscopo
constexpr unsigned long GPS_CADUCADO_MS = 5000;   // sin dato nuevo del GPS en 5 s la velocidad deja de valer
constexpr float ALFA_GIRO = 0.15f;                // filtro del giro alrededor de la vertical
constexpr float ALFA_ACELEROMETRO = 0.1f;         // filtro de la gravedad aparente
constexpr float GIRO_LSB_POR_GRADO_S = 131.0f;    // MPU6050 a ±250 °/s
constexpr int MUESTRAS_ARRANQUE = 200;            // error del giróscopo al encender (~1 s, moto quieta)
// El giro que se deduce del rumbo del GPS hace de control: la tumbada del giróscopo no puede alejarse de él
constexpr float MARGEN_GPS_GRADOS = 15.0f;        // cuánto se puede separar (el GPS va ~1 s por detrás)
constexpr float TUMBADA_MAX_GRADOS = 55.0f;       // más que esto en carretera es un error de medida
constexpr unsigned long RUMBO_CADUCADO_MS = 2500; // sin rumbo reciente solo queda el tope
constexpr unsigned long INTERVALO_REGISTRO_MS = 200; // registro en crudo (comando GIRO)
constexpr int BOTON_BOOT = 0;                          // Botón BOOT de la placa (GPIO0)
constexpr unsigned long PULSACION_RESET_MS = 10000;    // Mantener 10 s = reset de seguridad

// --- UUIDs Bluetooth BLE (Estándar UART) ---
#define SERVICE_UUID      "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
#define CHARACTERISTIC_RX "6E400002-B5A3-F393-E0A9-E50E24DCCA9E" // Recibe "C1" o "C2" desde Android
#define CHARACTERISTIC_TX "6E400003-B5A3-F393-E0A9-E50E24DCCA9E" // Envía la trama CSV de enviarTelemetria()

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

// --- Calibración C1/C2 (ya no se usa para la tumbada: con el giróscopo da igual cómo vaya
//     montado el sensor; se mantiene para que la pantalla de calibración de la app siga respondiendo) ---
float ux = 0.0f, uy = 0.0f, uz = 1.0f; // Vector Vertical (Arriba)
float rx = 1.0f, ry = 0.0f, rz = 0.0f; // Vector Transversal (Derecha)

// --- Tumbada con giróscopo ---
float gravX = 0.0f, gravY = 0.0f, gravZ = 1.0f; // gravedad aparente (acelerómetro suavizado, en g)
float giroVerticalFiltrado = 0.0f;              // rad/s alrededor de la gravedad aparente
float tumbadaActual = 0.0f;                     // grados, derecha positiva
unsigned long ultimaLecturaIMU = 0;
unsigned long paradoDesde = 0;                  // 0 = no está parado
// Error del giróscopo (°/s): el del arranque vale hasta que el GPS vea la moto parada
float sesgoArranqueX = 0.0f, sesgoArranqueY = 0.0f, sesgoArranqueZ = 0.0f;
double sumaParadoX = 0.0, sumaParadoY = 0.0, sumaParadoZ = 0.0;
unsigned long muestrasParado = 0;
// Control con el rumbo del GPS
float rumboAnterior = 0.0f;
unsigned long rumboAnteriorMs = 0;              // 0 = no hay rumbo anterior
float tumbadaGps = 0.0f;                        // grados, derecha positiva
unsigned long tumbadaGpsMs = 0;                 // 0 = todavía no se ha calculado
bool registrarGiro = false;
unsigned long ultimoRegistro = 0;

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

void escribirRegistroIMU(byte registro, byte valor) {
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(registro);
  Wire.write(valor);
  Wire.endTransmission(true);
}

void iniciarIMU() {
  Wire.begin(MPU_SDA, MPU_SCL);
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x6B); // Registro de energía
  Wire.write(0);    // Despertar sensor
  byte error = Wire.endTransmission(true);

  escribirRegistroIMU(0x1A, 3); // Filtro interno a ~44 Hz: quita ruido de las vibraciones del motor
  escribirRegistroIMU(0x1B, 0); // Giróscopo a ±250 °/s (131 por cada °/s)
  escribirRegistroIMU(0x1C, 0); // Acelerómetro a ±2 g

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

// Acelerómetro (en g) y giróscopo (en °/s) de una sola lectura: registros 0x3B a 0x48
void leerIMU(float &ax, float &ay, float &az, float &gx, float &gy, float &gz) {
  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x3B);
  Wire.endTransmission(false);
  Wire.requestFrom(MPU_ADDR, 14, true);

  int16_t rawAx = Wire.read() << 8 | Wire.read();
  int16_t rawAy = Wire.read() << 8 | Wire.read();
  int16_t rawAz = Wire.read() << 8 | Wire.read();
  Wire.read(); Wire.read(); // temperatura, no se usa
  int16_t rawGx = Wire.read() << 8 | Wire.read();
  int16_t rawGy = Wire.read() << 8 | Wire.read();
  int16_t rawGz = Wire.read() << 8 | Wire.read();

  ax = rawAx / 16384.0f; // ±2 g
  ay = rawAy / 16384.0f;
  az = rawAz / 16384.0f;
  gx = rawGx / GIRO_LSB_POR_GRADO_S;
  gy = rawGy / GIRO_LSB_POR_GRADO_S;
  gz = rawGz / GIRO_LSB_POR_GRADO_S;
}

// Error del giróscopo al encender: la media de ~1 s con la moto quieta (al dar el contacto)
void medirSesgoArranque() {
  float sx = 0, sy = 0, sz = 0;
  for (int i = 0; i < MUESTRAS_ARRANQUE; i++) {
    float ax, ay, az, gx, gy, gz;
    leerIMU(ax, ay, az, gx, gy, gz);
    sx += gx; sy += gy; sz += gz;
    if (i == 0) { gravX = ax; gravY = ay; gravZ = az; }
    delay(5);
  }
  sesgoArranqueX = sx / MUESTRAS_ARRANQUE;
  sesgoArranqueY = sy / MUESTRAS_ARRANQUE;
  sesgoArranqueZ = sz / MUESTRAS_ARRANQUE;
  Serial.printf("IMU: Error del giroscopio al arrancar: %.2f, %.2f, %.2f deg/s\n",
                sesgoArranqueX, sesgoArranqueY, sesgoArranqueZ);
}

bool gpsVigente() {
  return gps.speed.isValid() && gps.speed.age() < GPS_CADUCADO_MS;
}

// Tumbada que sale de cuánto cambia el rumbo del GPS entre dos datos: tan(tumbada) = v · ω / g.
// Es lenta (1 dato por segundo) pero no depende del sensor, así que sirve para cazar lecturas absurdas.
void actualizarTumbadaGps() {
  if (!gps.course.isUpdated()) return;
  float rumbo = gps.course.deg(); // leerlo lo marca como ya visto
  unsigned long ahora = millis();
  if (!gpsVigente() || gps.speed.mps() < VELOCIDAD_MIN_MS) {
    rumboAnteriorMs = 0; // parado el rumbo no significa nada
    return;
  }
  if (rumboAnteriorMs != 0 && ahora - rumboAnteriorMs < RUMBO_CADUCADO_MS && ahora > rumboAnteriorMs) {
    float cambio = rumbo - rumboAnterior;
    if (cambio > 180.0f) cambio -= 360.0f;
    if (cambio < -180.0f) cambio += 360.0f;
    float omega = cambio * PI / 180.0f / ((ahora - rumboAnteriorMs) / 1000.0f); // a la derecha, positivo
    tumbadaGps = atan(gps.speed.mps() * omega / G) * 180.0f / PI;
    tumbadaGpsMs = ahora;
  }
  rumboAnterior = rumbo;
  rumboAnteriorMs = ahora;
}

// La tumbada del giróscopo, sin alejarse de la del GPS más del margen y sin pasar del tope
float limitarTumbada(float delGiro) {
  if (tumbadaGpsMs != 0 && millis() - tumbadaGpsMs < RUMBO_CADUCADO_MS) {
    delGiro = constrain(delGiro, tumbadaGps - MARGEN_GPS_GRADOS, tumbadaGps + MARGEN_GPS_GRADOS);
  }
  return constrain(delGiro, -TUMBADA_MAX_GRADOS, TUMBADA_MAX_GRADOS);
}

/*
 * Tumbada con la misma fórmula que el modo móvil (CalculoTumbada.kt):
 *
 *   tan(tumbada) = v · ω / g   con ω el giro alrededor de la vertical de verdad.
 *
 * El sensor va tumbado con la moto, así que el giro que ve alrededor de la gravedad aparente es
 * ω · cos(tumbada), y entonces sin(tumbada) = v · giro medido / g. Da igual cómo esté montado,
 * porque el giro se proyecta sobre la gravedad que ve el propio sensor: no hace falta calibrar.
 * Con solo el acelerómetro, en una curva estable la gravedad y la fuerza de la curva suman una
 * fuerza que apunta al suelo de la moto y se mediría casi 0°.
 */
void actualizarTumbada() {
  unsigned long ahora = millis();
  if (ahora - ultimaLecturaIMU < INTERVALO_IMU_MS) return;
  ultimaLecturaIMU = ahora;

  float ax, ay, az, gx, gy, gz;
  leerIMU(ax, ay, az, gx, gy, gz);

  // Gravedad aparente: el acelerómetro suavizado (incluye la fuerza de la curva, a propósito)
  gravX += ALFA_ACELEROMETRO * (ax - gravX);
  gravY += ALFA_ACELEROMETRO * (ay - gravY);
  gravZ += ALFA_ACELEROMETRO * (az - gravZ);

  // Error del giróscopo: con la moto parada al menos 2 s (según el GPS) se mide y se resta
  float velocidadMs = gpsVigente() ? gps.speed.mps() : 0.0f;
  if (gpsVigente() && velocidadMs < PARADO_MS) {
    if (paradoDesde == 0) paradoDesde = ahora;
  } else {
    paradoDesde = 0;
  }
  if (paradoDesde != 0 && ahora - paradoDesde >= PARADO_MIN_MS) {
    sumaParadoX += gx; sumaParadoY += gy; sumaParadoZ += gz;
    muestrasParado++;
  }
  float sesgoX = muestrasParado > 0 ? sumaParadoX / muestrasParado : sesgoArranqueX;
  float sesgoY = muestrasParado > 0 ? sumaParadoY / muestrasParado : sesgoArranqueY;
  float sesgoZ = muestrasParado > 0 ? sumaParadoZ / muestrasParado : sesgoArranqueZ;

  // Giro alrededor de la gravedad aparente, en rad/s (positivo en sentido antihorario)
  float modulo = sqrt(gravX * gravX + gravY * gravY + gravZ * gravZ);
  float giroVertical = 0.0f;
  if (modulo > 1e-6f) {
    giroVertical = ((gx - sesgoX) * gravX + (gy - sesgoY) * gravY + (gz - sesgoZ) * gravZ) / modulo;
    giroVertical *= PI / 180.0f;
  }
  giroVerticalFiltrado += ALFA_GIRO * (giroVertical - giroVerticalFiltrado);

  // Una curva a la derecha gira en sentido horario (negativo): el signo menos la deja positiva
  if (velocidadMs < VELOCIDAD_MIN_MS) {
    tumbadaActual = 0.0f;
  } else {
    float seno = constrain(-velocidadMs * giroVerticalFiltrado / G, -1.0f, 1.0f);
    tumbadaActual = limitarTumbada(asin(seno) * 180.0f / PI);
  }

  // Para buscar la causa de las lecturas absurdas: el giro sin tratar, activado con el comando GIRO
  if (registrarGiro && ahora - ultimoRegistro >= INTERVALO_REGISTRO_MS) {
    ultimoRegistro = ahora;
    Serial.printf("GIRO;%lu;%.2f;%.2f;%.2f;%.2f;%.2f;%.2f;%.2f;%.2f;%.2f;%.1f;%.1f;%.1f\n",
                  ahora, gx, gy, gz, sesgoX, sesgoY, sesgoZ, ax, ay, az,
                  velocidadMs * 3.6f, tumbadaActual, tumbadaGps);
  }

  // Pico de la ventana de 2 s (conservando el signo)
  if (abs(tumbadaActual) > abs(maxInclinacion2s)) {
    maxInclinacion2s = tumbadaActual;
  }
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
  } else if (comandoPendiente == "GIRO") {
    registrarGiro = !registrarGiro;
    Serial.println(registrarGiro ? "GIRO;ms;gx;gy;gz;sesgoX;sesgoY;sesgoZ;ax;ay;az;kmh;tumbada;tumbadaGps"
                                 : "REGISTRO del giro apagado.");
  }
  comandoPendiente = "";
}

// =========================================================================
// 5. TRANSMISIÓN DE TELEMETRÍA
// =========================================================================

void enviarTelemetria() {
  if (millis() - ultimoEnvio < INTERVALO_ENVIO_MS) return;
  ultimoEnvio = millis();

  float inclinacionActual = tumbadaActual;
  // Sin señal se manda 0 (la app ya lo trata como "sin GPS"), no el último dato que hubo
  bool hayPosicion  = gps.location.isValid() && gps.location.age() < GPS_CADUCADO_MS;
  double latitud    = hayPosicion  ? gps.location.lat() : 0.0;
  double longitud   = hayPosicion  ? gps.location.lng() : 0.0;
  double velocidad  = gpsVigente() ? gps.speed.kmph()   : 0.0;

  float picoAEnviar = maxInclinacion2s;

  // Reiniciar maxInclinacion2s cada 2000 ms
  if (millis() - ultimoReseteoMax >= INTERVALO_MAX_INCLINACION_MS) {
    ultimoReseteoMax = millis();
    maxInclinacion2s = 0.0f;
  }

  // Calidad del GPS, para saber si una posición es de fiar: satélites usados y HDOP (1 = muy buena, más de 5 = mala).
  // Vacíos si el módulo no ha dicho nada en los últimos 5 s.
  bool haySatelites = gps.satellites.isValid() && gps.satellites.age() < GPS_CADUCADO_MS;
  bool hayHdop      = gps.hdop.isValid() && gps.hdop.age() < GPS_CADUCADO_MS;
  String satelites  = haySatelites ? String(gps.satellites.value()) : "";
  String hdop       = hayHdop ? String(gps.hdop.hdop(), 2) : "";

  // Formato CSV esperado por Android: "latitud,longitud,velocidad,inclinacionActual,maxInclinacion2s,satelites,hdop"
  String trama = String(latitud, 6) + "," +
                 String(longitud, 6) + "," +
                 String(velocidad, 1) + "," +
                 String(inclinacionActual, 1) + "," +
                 String(picoAEnviar, 1) + "," +
                 satelites + "," +
                 hdop;

  Serial.printf("CSV -> %s | Sats: %s | HDOP: %s | BLE: %s\n",
                trama.c_str(),
                haySatelites ? satelites.c_str() : "-",
                hayHdop ? hdop.c_str() : "-",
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
  medirSesgoArranque();
  iniciarBLE();
}

void loop() {
  actualizarGPS();
  actualizarTumbadaGps();
  actualizarTumbada();
  gestionarReconexionBLE();
  vigilarBotonReset();
  procesarComandos();
  enviarTelemetria();
}