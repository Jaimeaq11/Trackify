#include <Wire.h>
#include <Preferences.h>
#include <TinyGPSPlus.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// --- Pines y Constantes ---
constexpr int GPS_RX = 16, GPS_TX = 17;
constexpr int MPU_SDA = 21, MPU_SCL = 22;
constexpr int MPU_ADDR = 0x68;
constexpr unsigned long INTERVALO_ENVIO_MS = 200; // 5 envíos por segundo (cada 200 ms)
constexpr unsigned long INTERVALO_MAX_INCLINACION_MS = 2000; // Ventana de 2 segundos para pico de inclinación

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
  BLEDevice::init("Trackify_ESP32");
  BLEDevice::setMTU(128);
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new ServerCallbacks());

  BLEService *pService = pServer->createService(SERVICE_UUID);
  
  pTxCharacteristic = pService->createCharacteristic(
    CHARACTERISTIC_TX, BLECharacteristic::PROPERTY_NOTIFY
  );
  pTxCharacteristic->addDescriptor(new BLE2902());

  BLECharacteristic *pRxCharacteristic = pService->createCharacteristic(
    CHARACTERISTIC_RX, BLECharacteristic::PROPERTY_WRITE
  );
  pRxCharacteristic->setCallbacks(new RxCallbacks());

  pService->start();
  pServer->getAdvertising()->start();
  Serial.println("BLE: Esperando conexion desde la app movil...");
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

  if (comandoPendiente == "C1") {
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
  procesarComandos();
  enviarTelemetria();
}