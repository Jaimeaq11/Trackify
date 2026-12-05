#include <TinyGPSPlus.h>
#include <Wire.h>
#include <MPU6050_light.h>

// --- Configuración ---
constexpr int GPS_RX = 16, GPS_TX = 17;
constexpr int MPU_SDA = 21, MPU_SCL = 22;
constexpr float TOLERANCIA_GRADOS = 1.0;
constexpr unsigned long TIEMPO_CALIBRACION_MS = 1500;
constexpr unsigned long INTERVALO_PRINT_MS = 500;

TinyGPSPlus gps;
MPU6050 mpu(Wire);
HardwareSerial gpsSerial(2);

unsigned long tiempoQuieto = 0;
unsigned long ultimoPrint = 0;

// --- Funciones auxiliares ---

void iniciarSensores() {
  Serial.begin(115200);
  gpsSerial.begin(9600, SERIAL_8N1, GPS_RX, GPS_TX);
  Wire.begin(MPU_SDA, MPU_SCL);

  while (mpu.begin() != 0) {
    Serial.println("Error conectando con MPU6050. Reintentando...");
    delay(500);
  }
  Serial.printf("Pon el sensor recto (+/- %.1f deg) y quieto para calibrar...\n", TOLERANCIA_GRADOS);
}

void leerGPS() {
  while (gpsSerial.available() > 0) {
    gps.encode(gpsSerial.read());
  }
}



void mostrarDatos() {
  if (millis() - ultimoPrint < INTERVALO_PRINT_MS) return;
  ultimoPrint = millis();

  if (gps.location.isValid()) {
    Serial.printf("X: %.1f | Y: %.1f | Lat: %.6f | Lon: %.6f | Vel: %.1f km/h\n",
                  mpu.getAngleX(), mpu.getAngleY(),
                  gps.location.lat(), gps.location.lng(), gps.speed.kmph());
  } else {
    Serial.printf("X: %.1f | Y: %.1f | Buscando satelites... (Bytes: %lu)\n",
                  mpu.getAngleX(), mpu.getAngleY(), gps.charsProcessed());
  }
}

// --- Programa principal ---

void setup() {
  iniciarSensores();
}

void loop() {
  mpu.update();
  leerGPS();

  mostrarDatos();
}