#include <TinyGPSPlus.h>
#include <Wire.h>
#include <MPU6050_light.h>

// --- Configuración ---
constexpr int GPS_RX = 16, GPS_TX = 17;
constexpr int I2C_SDA = 21, I2C_SCL = 22;
constexpr float TOLERANCIA_GRADOS = 2.0;
constexpr unsigned long TIEMPO_CALIBRACION_MS = 1500;
constexpr unsigned long INTERVALO_PRINT_MS = 500;

TinyGPSPlus gps;
MPU6050 mpu(Wire);
HardwareSerial gpsSerial(2);

bool calibrado = false;
unsigned long tiempoQuieto = 0;
unsigned long ultimoPrint = 0;

// --- Funciones auxiliares ---

void iniciarSensores() {
  Serial.begin(115200);
  gpsSerial.begin(9600, SERIAL_8N1, GPS_RX, GPS_TX);
  Wire.begin(I2C_SDA, I2C_SCL);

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

void calibrarMPU() {
  float anguloSuelo = atan2(mpu.getAccY(), mpu.getAccZ()) * 180.0 / PI;

  if (abs(anguloSuelo) <= TOLERANCIA_GRADOS) {
    if (tiempoQuieto == 0) tiempoQuieto = millis();

    if (millis() - tiempoQuieto >= TIEMPO_CALIBRACION_MS) {
      Serial.println("Calibrando cero... no lo muevas.");
      mpu.calcOffsets();
      calibrado = true;
      Serial.println("¡Calibrado! Listo para medir.");
    }
  } else {
    tiempoQuieto = 0;
    if (millis() - ultimoPrint >= 300) {
      ultimoPrint = millis();
      Serial.printf("Sensor inclinado (%.1f deg). Enderezalo para empezar.\n", anguloSuelo);
    }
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

  if (!calibrado) {
    calibrarMPU();
    return;
  }

  mostrarDatos();
}