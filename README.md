<p align="center">
  <img src="logo.svg" alt="Trackify" width="180">
</p>

<h1 align="center">Trackify</h1>

<p align="center">
  Telemetría para motoristas: inclinación, velocidad y GPS en tiempo real, rutas guardadas en la nube.
</p>

---

Trackify mide cuánto te tumbas en cada curva. Un dispositivo en la moto (ESP32 + sensor inercial + GPS) envía
los datos por Bluetooth Low Energy al móvil, la app graba la ruta y al terminar la sube a un backend que la guarda
en PostgreSQL. Después puedes consultar tu historial, récords y la trazada de cada salida desde el móvil o la web.

## Partes del proyecto

| Carpeta | Qué es |
| --- | --- |
| [`AndroidStudio`](AndroidStudio) | App Android en Kotlin con Material Design 3: conexión BLE, grabación de rutas, historial y perfil. |
| [`TrackifyBackend`](TrackifyBackend) | API REST y web en Spring Boot (JWT, Google OAuth2, Thymeleaf) contra PostgreSQL en Supabase. |
| [`ArduinoIDE`](ArduinoIDE) | Firmware del ESP32: lectura del MPU6050 y del GPS, calibración y servidor BLE. |

## Stack

- **Hardware:** ESP32, MPU6050/6500, GPS ATGM336H/NEO.
- **Móvil:** Kotlin, Material Design 3, Retrofit, `BluetoothGatt`.
- **Backend:** Java 21, Spring Boot 4, Spring Security (JWT + OAuth2), Spring Data JPA.
- **Base de datos:** PostgreSQL en Supabase.

Trabajo de Fin de Grado de Ingeniería Informática, Universidad de Huelva.
