#include <Wire.h>
#include <MPU6050_light.h>

MPU6050 mpu(Wire);

bool calibrado = false;
unsigned long tiempoQuieto = 0;
unsigned long ultimoPrint = 0;

void setup() {
  Serial.begin(115200);
  Wire.begin(21, 22);
  
  byte status = mpu.begin();
  while (status != 0) {
    Serial.println("Error conectando con MPU6050...");
    delay(500);
    status = mpu.begin();
  }
  
  Serial.println("Pon el sensor recto (+/- 5 grados) y dejalo quieto para calibrar...");
}

void loop() {
  // 1. Se ejecuta SIEMPRE sin delay() que lo frene
  mpu.update();

  // 2. Espera a que esté plano y quieto 1.5s antes de hacer calcOffsets()
  if (!calibrado) {
    float anguloSuelo = atan2(mpu.getAccY(), mpu.getAccZ()) * 180.0 / PI;

    if (abs(anguloSuelo) <= 1) {
      if (tiempoQuieto == 0) tiempoQuieto = millis();

      if (millis() - tiempoQuieto >= 1500) {
        Serial.println("Calibrando cero... no lo muevas");
        mpu.calcOffsets();
        calibrado = true;
        Serial.println("Calibrado! Listo para medir.");
      }
    } else {
      tiempoQuieto = 0;
      if (millis() - ultimoPrint >= 300) {
        ultimoPrint = millis();
        Serial.print("Sensor inclinado (");
        Serial.print(anguloSuelo, 1);
        Serial.println(" deg). Enderezalo para empezar.");
      }
    }
    return;
  }

  // 3. Imprime cada 50 ms usando millis() en lugar de delay(50)
  if (millis() - ultimoPrint >= 500) {
    ultimoPrint = millis();
    Serial.print("X: "); Serial.print(mpu.getAngleX(), 1);
    Serial.print(" | Y: "); Serial.println(mpu.getAngleY(), 1);
  }
}