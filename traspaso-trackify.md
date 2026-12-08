# Documento de Traspaso: El TumbóMetro / Trackify (TFG)

## 1. Idea de la app, objetivos, usuarios y alcance

**El TumbóMetro** (renombrado posteriormente en el repositorio, la app Android y el dispositivo Bluetooth como **Trackify**) es un sistema de telemetría para motoristas que mide en tiempo real el ángulo de inclinación ("tumbada"), la velocidad y la posición GPS mediante un dispositivo físico embarcado en la moto, envía los datos por Bluetooth Low Energy (BLE) a una aplicación móvil y los almacena en la nube para su consulta posterior. De forma informal, el proyecto se resume como una aplicación para registrar rutas en moto y comprobar cuánto se inclina en cada curva.

* **Objetivos del proyecto:**
* Capturar telemetría física en tiempo real desde la motocicleta (inclinación 3D, velocidad y coordenadas GPS) mediante un microcontrolador conectado a la batería de la moto.


* Gestionar la grabación de rutas desde una aplicación móvil Android como interfaz principal, tolerante a zonas sin cobertura móvil al acumular los puntos en local durante el trayecto y subirlos al finalizar.


* Autenticar usuarios de forma segura y persistir sus rutas y puntos de telemetría en una base de datos relacional en la nube a través de una API REST.


* Permitir que cada piloto consulte su historial de salidas, métricas y récords personales (manteniendo la posibilidad de visualizar también los datos desde el ordenador).




* **Usuarios objetivo:**
* Motoristas particulares registrados en la plataforma; cada usuario accede únicamente a sus propios datos, rutas y estadísticas.




* **Alcance cerrado para el TFG:**
* Sistema dividido en cuatro capas: Hardware embarcado (ESP32 + IMU + GPS), App Móvil Android (interfaz principal), Backend API REST (Spring Boot) y Base de Datos en la nube (PostgreSQL en Supabase).


* Se asume una única motocicleta por usuario (sin gestión de múltiples vehículos).


* Uso estrictamente privado de los datos (sin funciones de red social ni compartición pública).


* Desarrollo realizado íntegramente desde casa (descartado el trabajo desde la red de la universidad).





---

## 2. Requisitos del TFG: carrera, normas, formato y fechas

* **Universidad y titulación:** Grado en Ingeniería Informática en la Universidad de Huelva (UHU), adscrito al Departamento de Tecnologías de la Información (Área de Lenguajes y Sistemas Informáticos).


* **Modalidad:** Proyecto de ingeniería en el ámbito profesional (según el borrador del Anexo II).


* **Competencia principal seleccionada (Anexo II):** **CC08** (*"Capacidad para analizar, diseñar, construir y mantener aplicaciones de forma robusta, segura y eficiente, eligiendo el paradigma y los lenguajes de programación más adecuados"*).


* **Datos administrativos del alumno y tutor:**
* Nombre de pila del estudiante: Jaime.


* Apellidos del estudiante, DNI, correo universitario (`@alu.uhu.es`) y nombre del tutor: **por confirmar**.


* **Normas y formato:**
* *Anexo II:* Se redactó un borrador inicial siguiendo la estructura de un compañero (con el enfoque web antiguo), pero posteriormente se decidió no modificarlo ni volver a tramitarlo tras reenfocar el proyecto hacia el móvil y el hardware.


* *Normativa específica de la memoria (plantilla oficial, extensión mínima/máxima, formato de entrega y criterios del tribunal):* **por confirmar**.


* **Fechas:**
* *Fecha que figuraba en el borrador del Anexo II (validación tutor/alumno):* `20/09/2026` (tomada de la plantilla de referencia; estado administrativo real: **por confirmar**).


* *Fecha de entrega/depósito de la memoria y fecha de defensa ante el tribunal:* **por confirmar**.



---

## 3. Funcionalidades: hechas, pendientes y descartadas

### Hechas (implementadas en el código)

* **Firmware ESP32 (Arduino C++):**
* Lectura continua del sensor inercial MPU6050/6500 por I2C con filtrado paso bajo (`0.85` / `0.15`) y cálculo vectorial 3D de inclinación (`atan2`) independiente de la postura física en la que se monte la caja en la moto.


* Calibración en 2 pasos (`C1` con la moto recta y `C2` inclinada hacia la derecha) persistida en la memoria Flash interna del ESP32 (`Preferences`).


* Lectura de coordenadas GPS y velocidad por puerto serie UART2 mediante `TinyGPSPlus`.


* Servidor Bluetooth Low Energy (BLE UART) anunciado como `Trackify_ESP32` (tras renombrarlo desde `ElTumbometro_ESP32`) que recibe comandos `C1`/`C2` y transmite tramas CSV (`latitud,longitud,velocidad,inclinacion`) cada 200 ms.




* **Backend Spring Boot (`com.jaime.trackifybackend`, carpeta `TrackifyBackend`):**
* Seguridad configurada con Spring Security: autenticación tradicional, Google OAuth2, Remember-Me, cifrado de contraseñas con BCrypt y emisión/validación de tokens JWT para la app móvil.


* Modelo de datos JPA (`Usuario`, `Ruta`, `PuntoTelemetria`/`Datos` y `Moto`) conectado a PostgreSQL en Supabase con generación automática de esquema vía Hibernate.


* Endpoints REST operativos para registro/login JWT, guardado de rutas completas con sus puntos (`POST /api/rutas`) y consulta del historial de rutas del usuario (`GET /api/rutas`).


* Vistas web iniciales en Thymeleaf + Tailwind CSS con estética *Dark Glass* (`registro.html` y `editar_perfil.html`) y subida de avatares (`ISubirArchivosService`).




* **App Móvil Android (`com.example.trackifyandroidstudio`):**
* Interfaz en Kotlin con Material Design 3 y navegación inferior (`BottomNavigationView`) dividida en tres pestañas: `TelemetriaFragment`, `HistorialFragment` y `PerfilFragment`.


* Pantallas de inicio de sesión (`LoginActivity`) y registro (`RegistroActivity`) con almacenamiento local de sesión y token JWT (`SessionManager`).


* Escaneo y conexión BLE real con `Trackify_ESP32`, solicitud de permisos en tiempo de ejecución, negociación de MTU a 128 bytes, envío de comandos de calibración (`C1`/`C2`) y recepción en tiempo real de inclinación y velocidad.


* Grabación de rutas en memoria local con cronómetro, cálculo de distancia real acumulada mediante la fórmula de Haversine, diálogo para asignar nombre y descripción al finalizar, y subida al servidor mediante Retrofit (`Bearer <token>`).


* Consulta del listado de rutas guardadas en `HistorialFragment` y cierre de sesión.




* **Identidad visual:**
* Diseño de logotipo minimalista generado (isotipo con la letra "T", trazo curvo en azul cian eléctrico y líneas blancas simulando inclinación).





### Pendientes (correcciones y mejoras por hacer)

* **Corrección de fallos detectados en la App Android:**
* Desbloquear la barra de navegación inferior (`BottomNavigationView`) tras cerrar el diálogo de guardar ruta (eliminar `android:fitsSystemWindows="true"` en `activity_main.xml`).


* Reiniciar el cronómetro (`segundos = 0L` y actualización visual a `00:00`) en `TelemetriaFragment.kt` tras guardar una ruta con éxito.


* Mostrar aviso al usuario en `LoginActivity` cuando el servidor rechace las credenciales (actualmente no ocurre nada al fallar el login).


* Iniciar sesión automáticamente tras completar `RegistroActivity` para entrar directo a la app en lugar de redirigir al login.


* Refrescar dinámicamente el nombre del piloto en la barra superior de `TelemetriaFragment` (`onResume`) al modificarlo en `PerfilFragment`.


* Deshabilitar visualmente el botón "Iniciar Ruta" hasta que exista una conexión BLE activa con el ESP32.




* **Nuevas funcionalidades y ajustes solicitados:**
* *Optimización de muestreo vs. almacenamiento:* Mantener muestreo continuo del MPU6050 y envío BLE cada 200 ms con 5 campos (`lat,lon,vel,inclinacionActual,maxInclinacion2s`) para fluidez en pantalla, pero guardar en `listaPuntos` (y Supabase) solo 1 punto cada 2000 ms conservando el pico máximo de inclinación de cada tramo de 2 segundos.


* *Diálogo de guardar ruta:* Añadir botón "Cancelar" con confirmación secundaria (`¿Seguro que quieres cancelar? Sí/No`).


* *Limpieza de pantalla principal:* Mover los botones de calibración (`C1` y `C2`) fuera de `TelemetriaFragment`.


* *Perfil de piloto:* Ampliar `PerfilFragment` para mostrar más datos, estadísticas globales (rutas totales, km acumulados, récord de inclinación) y permitir editar el perfil desde el móvil.


* *Detalle de ruta:* Reducir la información mostrada en las tarjetas de `HistorialFragment` y abrir una pantalla/panel de detalle al pulsar una ruta con información completa, mapa de trazada (ej. OSMDroid) y opción de eliminar/editar (`DELETE /api/rutas/{id}`).


* *Modo offline (opcional):* Guardar rutas localmente en el teléfono si falla la conexión con el servidor al finalizar para sincronizarlas más tarde.




* **Hardware y montaje final:**
* Instalar definitivamente el conjunto en una caja estanca en la moto alimentado desde la batería (12V–14.5V) mediante fusible de 2A y convertidor Buck DC-DC ajustado a 5.0V (preferiblemente bajo llave de contacto).




* **Web secundaria (opcional, solo si sobra tiempo):**
* Añadir vista `/mis-rutas` en Thymeleaf para visualizar en ordenador rutas, mapas (Leaflet) y gráficas (Chart.js) leyendo los datos ya existentes en Supabase.




* **Memoria del TFG:**
* Redacción del documento completo de la memoria (**por confirmar** grado de avance actual).



### Descartadas (fuera del alcance del TFG)

* **Red social y comunidad:** Publicación de rutas públicas, feeds de otros pilotos, sistema de seguidores o rankings competitivos entre usuarios.


* **Garaje multi-moto:** CRUD de motocicletas por usuario y selección de moto al iniciar cada ruta (las clases `Moto.java` y `MotoRepository.java` creadas al principio se conservan en el proyecto sin uso funcional).


* **Web como interfaz principal:** Se descartó seguir maquetando vistas web en Thymeleaf (como finalizar `editar_perfil.html` o rediseñar la portada) para centrar el esfuerzo en la app Android y la API REST.


* **Modificación del Anexo II y trabajo desde la UHU:** Se descartó reescribir el Anexo II y trabajar conectado a la red Wi-Fi de la universidad.



---

## 4. Tecnologías, arquitectura y base de datos

| Capa | Tecnologías y herramientas | Motivo de la decisión |
| --- | --- | --- |
| **Hardware embarcado** | **ESP32 (D0WD-V3)**, **MPU6050/6500** (I2C, pines 21/22, `0x68`), **GPS ATGM336H/NEO** (UART2, pines 16/17, 9600 bps), **Buck DC-DC 12V→5V + fusible 2A**, Arduino IDE (C++). | El ESP32 integra BLE nativo, doble núcleo y memoria Flash (`Preferences`) a bajo coste. No lleva tarjeta SIM; delega la conexión a Internet en el móvil. La calibración 3D en 2 pasos permite fijar el sensor en cualquier ángulo en la moto y el convertidor Buck protege la placa frente a los 14.5V del alternador.

 |
| **Comunicación BLE** | **Bluetooth Low Energy (GATT / UART)** (`SERVICE_UUID: 6E400001-B5A3-F393-E0A9-E50E24DCCA9E`), trama CSV. | Permite transmitir telemetría continua al teléfono con bajo consumo energético y sin depender de cobertura móvil durante rutas por zonas de montaña.

 |
| **App Móvil** | **Android Nativo en Kotlin**, Android Studio, **Material Design 3**, **Retrofit + Gson**, API nativa `BluetoothGatt`. | Control directo sobre los callbacks BLE de Android (permisos Android 12+, negociación de MTU a 128 bytes) y despliegue directo en el teléfono de pruebas del alumno (Xiaomi).

 |
| **Backend** | **Java 21**, **Spring Boot 4.0.0**, Spring Web, Spring Security (OAuth2 + JWT), Spring Data JPA (Hibernate 7.1.8), Lombok, Validation, Maven, IntelliJ IDEA. | Aprovecha la base ya iniciada por el alumno. Evita que el móvil conecte directo a la base de datos por seguridad y expone una API REST JSON reutilizable tanto desde Android como desde una futura vista web.

 |
| **Base de Datos** | **PostgreSQL 17.6** alojado en **Supabase** (región `aws-1-eu-west-3`), **Transaction Pooler (puerto `6543`)**. | Base de datos relacional gestionada en la nube sin coste, accesible desde cualquier ordenador mediante variables de entorno y compatible con la generación automática de tablas de Hibernate.

 |

### Estructura de la Base de Datos (Entidades JPA)

* **`usuarios` (`Usuario`):** `id`, `nombre`, `email` (único), `contrasenia` (cifrada con BCrypt), `fotoURL`, `rol`.


* **`ruta` (`Ruta`):** `id`, `nombre`, `fecha`, `horaInicio`, `horaFin`, `descripcion`, `distanciaKm`, `duracionSegundos`, `velocidadMaxima`, `inclinacionMaxima`, `fotoURL`, relación `@ManyToOne` con `Usuario` y `@OneToMany(cascade = CascadeType.ALL)` con los puntos de telemetría.


* **`punto_telemetria` / `datos` (`PuntoTelemetria`):** `id`, `latitud`, `longitud`, `velocidad`, `inclinacion`, `timestamp`/`hora`, relación `@ManyToOne` con `Ruta`.


* **`moto` (`Moto`):** `id`, `marca`, `modelo`, `cilindrada`, `color`, `potencia`, relación `@ManyToOne` con `Usuario` (mantenida en el código sin uso activo tras el recorte de alcance).



---

## 5. Estado actual del código y de la memoria

* **Estructura del repositorio (`Trackify`):** Repositorio Git ubicado en la carpeta raíz `Trackify` (actualmente dentro de `C:\Users\Jaime\OneDrive\Trackify`) que agrupa los subproyectos de Backend (`TrackifyBackend`), App Móvil (`AndroidStudio` / `TrackifyAndroidStudio`) y el código del ESP32.


* **Backend (`TrackifyBackend`):**
* Arranca correctamente en local en el puerto `8080` conectado a Supabase mediante HikariCP.


* Variables de entorno configuradas en las *Run Configurations* de IntelliJ IDEA: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLIENT_ID`, `CLIENT_SECRET`, `REMEMBER_ME_KEY`.


* El código fuente interno exacto de `RutaRestController` y `Seguridad.java` tras añadir JWT no figura pegado en el historial reciente (**por confirmar** detalles exactos de implementación), aunque está confirmado que soporta login/registro con token JWT, guardado de rutas (`POST /api/rutas`) y consulta de rutas (`GET /api/rutas`).




* **App Móvil (`TrackifyAndroidStudio`):**
* Compila y se ejecuta en dispositivo físico Android con tema oscuro Material Design 3.


* Configuración de Gradle ajustada por el asistente de Android Studio para sacar la carpeta `build` a `C:/AndroidBuilds/Trackify` y evitar bloqueos de archivos con OneDrive.


* El código completo de `MainActivity.kt` y `TelemetriaFragment.kt` está disponible y operativo; los archivos internos de `LoginActivity.kt`, `RegistroActivity.kt`, `HistorialFragment.kt`, `PerfilFragment.kt` y los XML de layout no están pegados completos en el historial (**por confirmar** su código exacto antes de editarlos).




* **Hardware ESP32:**
* Flasheado y probado en placa `ESP32-D0WD-V3` por puerto `COM3`; comunica correctamente por BLE con la app Android enviando tramas de 4 campos.




* **Memoria del TFG:**
* Solo existe el borrador del Anexo II. El estado de redacción de la memoria principal del TFG es **por confirmar**.





---

## 6. Problemas abiertos y siguientes pasos

### Problemas abiertos

1. **Fallos de UI/UX en Android pendientes de corregir:**
* La `BottomNavigationView` queda bloqueada tras cerrar el diálogo de guardar ruta debido a `android:fitsSystemWindows="true"` en `activity_main.xml`.


* El cronómetro no vuelve a `00:00` al finalizar y guardar una ruta en `TelemetriaFragment.kt`.


* Falta control de errores visible en `LoginActivity` ante credenciales incorrectas, inicio de sesión automático tras `RegistroActivity`, refresco del nombre en `TelemetriaFragment` tras editar el perfil y bloqueo visual del botón "Iniciar Ruta" mientras no haya conexión BLE.




2. **Sincronización del repositorio en OneDrive:**
* Mantener la carpeta raíz `Trackify` (incluyendo `.git` y la carpeta `target` de Maven) dentro de OneDrive provoca riesgo de conflictos/corrupción en Git al alternar entre el PC de sobremesa y el portátil, además de bloqueos de archivos al compilar en IntelliJ.




3. **Suspensión automática de Supabase:**
* Al usar el plan gratuito de Supabase, la base de datos se pausa tras 7 días sin actividad y requiere pulsar *Restore* en su panel web antes de arrancar Spring Boot.




4. **IP local fija en `ApiService.kt`:**
* La app móvil apunta por HTTP en texto claro (`usesCleartextTraffic="true"`) a la IP local del ordenador en la red doméstica (ej. `192.168.1.45:8080`), lo que requiere actualizarla si cambia la IP del PC o al cambiar de equipo.





### Siguientes pasos recomendados

1. **Corregir los bugs inmediatos de Android:** Actualizar `activity_main.xml` (quitar `fitsSystemWindows`), resetear `segundos = 0L` tras guardar ruta en `TelemetriaFragment.kt`, añadir feedback de error en `LoginActivity`, auto-login tras registro, actualización en `onResume` del nombre del piloto y deshabilitación de "Iniciar Ruta" sin conexión BLE.


2. **Optimizar la frecuencia de telemetría (200 ms visual / 2000 ms BD):** Actualizar el sketch del ESP32 para enviar `lat,lon,vel,inclinacionActual,maxInclinacion2s` cada 200 ms y modificar `TelemetriaFragment.kt` para registrar en `listaPuntos` solo 1 punto cada 2000 ms usando el pico máximo acumulado (`maxInclinacion2s`).


3. **Completar mejoras funcionales en Android:** Añadir botón "Cancelar" con confirmación al guardar ruta, reubicar los botones de calibración (`C1`/`C2`) fuera de la pantalla principal, enriquecer `PerfilFragment` con estadísticas reales y edición de perfil, e implementar la vista de detalle de ruta con mapa (OSMDroid) y borrado/edición (`DELETE /api/rutas/{id}`).


4. **Migrar la sincronización a GitHub:** Sacar la carpeta `Trackify` de OneDrive a una ruta local (ej. `C:\Proyectos\Trackify`) y usar un repositorio privado en GitHub para sincronizar el trabajo entre el sobremesa y el portátil.


5. **Pruebas finales en moto y redacción de la memoria del TFG**.



---

## 7. Mis preferencias de trabajo

* **Comunicación directa y práctica:** Respuestas al grano, en tono cercano e informal, con ejemplos concretos y sin rodeos teóricos innecesarios.


* **Enfoque MVP y pragmatismo:** Priorizar que el flujo principal funcione de forma limpia y estable antes de añadir complejidad; evitar sobreingeniería y funcionalidades accesorias que comprometan los plazos del TFG.


* **Evitar complejidad de bajo nivel innecesaria:** No profundizar en detalles internos complejos de APIs del sistema (como la fontanería interna de los callbacks BLE de Android) cuando basta con encapsularlos y centrarse en la lógica propia de la aplicación; mantener el código bien modularizado en funciones legibles.


* **Control explícito antes de editar archivos:** Al trabajar con asistentes/agentes de código sobre el proyecto local, **explicar siempre qué archivos se van a modificar y por qué antes de aplicar cambios**, esperar confirmación y avanzar paso a paso (archivo por archivo) en lugar de hacer modificaciones masivas simultáneas.


* **Entorno habitual:** Trabajo exclusivamente desde casa alternando entre PC de sobremesa y portátil con Windows, utilizando IntelliJ IDEA (Backend), Android Studio (App Android), Arduino IDE (ESP32) y asistentes IA/IDE como Antigravity.