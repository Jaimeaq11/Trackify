# Documento de Traspaso: El TumbóMetro / Trackify (TFG)

> Última actualización: 13/12/2026 (el enlace de verificación deja dentro en la web y abre la app con App Links; sin commitear).

## 1. Idea de la app, objetivos, usuarios y alcance

**El TumbóMetro** (renombrado posteriormente en el repositorio, la app Android, el backend y el dispositivo Bluetooth como **Trackify**) es un sistema de telemetría para motoristas que mide en tiempo real el ángulo de inclinación ("tumbada"), la velocidad y la posición GPS mediante un dispositivo físico embarcado en la moto, envía los datos por Bluetooth Low Energy (BLE) a una aplicación móvil y los almacena en la nube para su consulta posterior desde el móvil o desde la web. De forma informal, el proyecto se resume como una aplicación para registrar rutas en moto y comprobar cuánto se inclina en cada curva.

* **Objetivos del proyecto:**
  * Capturar telemetría física en tiempo real desde la motocicleta (inclinación 3D, velocidad y coordenadas GPS) mediante un microcontrolador conectado a la batería de la moto.
  * Gestionar la grabación de rutas desde una aplicación móvil Android como interfaz principal, tolerante a zonas sin cobertura al acumular los puntos en local durante el trayecto y subirlos al finalizar.
  * Autenticar usuarios de forma segura y persistir sus rutas y puntos de telemetría en una base de datos relacional en la nube a través de una API REST.
  * Permitir que cada piloto consulte su historial de salidas, métricas y récords personales, tanto en el móvil como en la web.

* **Usuarios objetivo:**
  * Motoristas particulares registrados en la plataforma; cada usuario accede únicamente a sus propios datos, rutas y estadísticas.

* **Alcance (ampliado el 09/12/2026 y ajustado el 11/12/2026):** aplicación completa y funcional para la defensa del TFG, **sin publicarla en Play Store**: la app se reparte como APK firmada en GitHub Releases. La gestión de usuarios y dispositivos se mantiene como diseño preparado para varios usuarios, probado con un único prototipo, y no se amplía más.
  * Sistema dividido en capas: Hardware embarcado (ESP32 + IMU + GPS), App Móvil Android (interfaz principal), Backend Spring Boot (API REST + web Thymeleaf como interfaz complementaria) desplegado en Render, y Base de Datos y almacenamiento de fotos en la nube (PostgreSQL y Storage en Supabase).
  * **Varias motos por usuario**, con **un dispositivo Trackify por moto** vinculado a la cuenta del usuario (identificado por la MAC del ESP32 y protegido con PIN BLE).
  * **Administradores** que gestionan usuarios, rutas y dispositivos desde la web, sin tocar la base de datos.
  * Hardware: por ahora el prototipo montado y cableado a mano (una PCB propia o una placa integrada queda para más adelante).
  * Uso privado de los datos (sin funciones de red social ni compartición pública); el acceso del admin se justifica como soporte y moderación.
  * Desarrollo realizado íntegramente desde casa.

---

## 2. Requisitos del TFG: carrera, normas, formato y fechas

* **Universidad y titulación:** Grado en Ingeniería Informática en la Universidad de Huelva (UHU), Departamento de Tecnologías de la Información (Área de Lenguajes y Sistemas Informáticos).
* **Modalidad:** Proyecto de ingeniería en el ámbito profesional (según el borrador del Anexo II).
* **Competencia principal seleccionada (Anexo II):** **CC08** (*"Capacidad para analizar, diseñar, construir y mantener aplicaciones de forma robusta, segura y eficiente, eligiendo el paradigma y los lenguajes de programación más adecuados"*).
* **Datos administrativos del alumno y tutor:**
  * Nombre de pila del estudiante: Jaime.
  * Apellidos, DNI, correo universitario (`@alu.uhu.es`) y nombre del tutor: **por confirmar**.
* **Normas y formato:**
  * *Anexo II:* existe un borrador inicial (con el enfoque web antiguo); se decidió no modificarlo ni volver a tramitarlo tras reenfocar el proyecto hacia el móvil y el hardware.
  * *Normativa específica de la memoria (plantilla, extensión, formato de entrega, criterios del tribunal):* **por confirmar**.
* **Fechas:** defensa prevista en **febrero de 2027**; hasta entonces se sigue ampliando la app (la prioridad es la app).

---

## 3. Funcionalidades: hechas, pendientes y descartadas

### Hechas (implementadas en el código)

* **Firmware ESP32 (Arduino C++, carpeta `ArduinoIDE`):**
  * Lectura continua del MPU6050/6500 por I2C con filtrado paso bajo (`0.85` / `0.15`) y cálculo vectorial 3D de inclinación (`atan2`) independiente de la postura de montaje.
  * Calibración en 2 pasos (`C1` moto recta, `C2` inclinada a la derecha) persistida en Flash (`Preferences`), con confirmación `CAL_OK` / `CAL_ERR` hacia la app.
  * GPS por UART2 con `TinyGPSPlus`.
  * Identidad por dispositivo: se anuncia como `Trackify-XXXXXX` (6 hex sacados de la MAC = **serie**), PIN de 6 cifras aleatorio guardado en Flash, `BLESecurity` con PIN estático y características cifradas (MITM). Comando serie `INFO` para ver serie y PIN; mantener BOOT 10 s borra emparejamientos y genera PIN nuevo.
  * Servidor BLE UART que envía cada 200 ms una trama CSV de 5 campos (`lat,lon,vel,inclinacionActual,maxInclinacion2s`) con el pico de inclinación de cada tramo de 2 s.
  * Vuelve a anunciarse desde el `loop` tras una desconexión (reconexión fiable).

* **Backend Spring Boot (`com.jaime.trackifybackend`, carpeta `TrackifyBackend`):**
  * Renombrado desde ElTumbometro (carpeta, paquete y `pom`).
  * Seguridad en **dos cadenas**: `/api/**` solo con JWT (sin sesión, devuelve 401 si el token caduca o el usuario ya no existe) para Android, y la web con sesión, CSRF, Remember-Me y Google OAuth2. Contraseñas con BCrypt.
  * Endpoints REST:
    * `POST /api/auth/login`, `POST /api/auth/registro` (sin token: la cuenta queda pendiente de verificar), `POST /api/auth/verificar` (la app manda el token del enlace y recibe el JWT), `POST /api/auth/reenviar-verificacion` y `POST /api/auth/google` (verifica el token de Google del móvil).
    * `GET /api/rutas`, `POST /api/rutas`, `PUT /api/rutas/{id}`, `DELETE /api/rutas/{id}` y `GET /api/rutas/{id}/puntos` (el listado ya no manda los puntos, `@JsonIgnore`).
    * `PUT /api/usuario/perfil` y `DELETE /api/usuario` (borra el usuario con todas sus rutas y puntos).
  * Estadísticas del piloto (`DTO/Estadisticas`) y utilidades de formato (`web/Formato`).
  * **Tests** con H2 en memoria (no necesitan Supabase ni variables de entorno): API, seguridad (401/403 entre usuarios), JWT, estadísticas y formatos.
  * **Despliegue en Render** con `Dockerfile` (Maven + Java 21) y `.dockerignore`; el puerto sale de `PORT` (8080 en local).
  * Script `arrancar-servidor.bat` que carga las variables del `.env` (el `.env` está en `.gitignore`).

* **Web (Thymeleaf + CSS propio `trackify.css`, sin Tailwind):**
  * Rehecha desde cero en el `commit 16` (se borró el prototipo antiguo) y rediseñada en el `commit 20`.
  * Landing con medidor de tumbada en directo simulado, marquesina de datos, funciones en bento y animaciones al hacer scroll.
  * Login y registro (correo o Google, recordarme) con panel lateral animado. El registro con correo pide verificarlo (ver "Verificación del correo").
  * Pantalla de bienvenida para completar el perfil (nombre, país, foto y bio).
  * Panel con estadísticas animadas, rutas recientes y récords.
  * Historial de rutas con buscador y ordenación.
  * Detalle de ruta con mapa Leaflet coloreado por tumbada, gráfica de inclinación y velocidad sincronizada con el mapa, editar y eliminar.
  * Mapa general con todas las rutas.
  * Perfil con estadísticas, edición con subida de foto, cerrar sesión y eliminar cuenta.
  * Estética: fondo aurora animado, tarjetas de cristal con foco que sigue al ratón, titulares con degradado (Space Grotesk).
  * Controladores en `controllers/web/` (`PublicoController`, `RutasController`, `PerfilController`, `ModeloComun`).

* **App Móvil Android (`com.example.trackifyandroidstudio`, carpeta `AndroidStudio`):**
  * Kotlin + Material Design 3 en tema oscuro, navegación inferior con `TelemetriaFragment`, `HistorialFragment` y `PerfilFragment`. Snackbars, iconos Material y formato común de fechas/km/duración/inclinación (`Formato.kt`).
  * Login y registro (correo o Google con Credential Manager, `GoogleAuthHelper`); tras registrarse con correo, diálogo "revisa tu correo" y en el login aviso con "Reenviar" si la cuenta no está verificada (`VerificacionCorreo`). El enlace del correo abre la app (`VerificarEnlaceActivity`, App Links) y entra sin contraseña. Sesión y JWT en `SessionManager`; si el token caduca se cierra sesión y vuelve al login (salvo al guardar una ruta, para no perderla).
  * Onboarding tras el registro (`OnboardingActivity`) y edición de perfil a pantalla completa (`EditarPerfilActivity`), con recorte de foto (zoom, mover, girar; `FotoPerfilHelper`) y foto de Google cargada con Coil.
  * Perfil con tarjeta de estadísticas (rutas, distancia total, tiempo en moto, récord de inclinación y velocidad máxima), ajustes de calibración y cerrar sesión, y "zona peligrosa" para eliminar la cuenta escribiendo `ELIMINAR`.
  * Calibración guiada en su propia pantalla (`CalibracionActivity`).
  * **BLE y grabación desacoplados de las pantallas:** `ConexionBle` (escaneo, permisos, MTU 128, reconexión automática si se pierde la señal o se apaga el Bluetooth) y `GrabacionRuta` (puntos, cronómetro con reloj del sistema, distancia Haversine sin sumar metros falsos parado o sin GPS).
  * **Servicio en primer plano** (`GrabacionService`) con notificación y cronómetro: la grabación sigue con la pantalla apagada o la app cerrada. La ruta se guarda en disco mientras se graba y se recupera al reabrir la app (sigue grabando, o queda pendiente si pasaron más de 30 min). El botón atrás manda la app a segundo plano.
  * Telemetría con un solo botón principal (Iniciar/Finalizar), deshabilitado sin dispositivo; al finalizar se puede nombrar, describir o descartar la ruta, con reintento si falla la subida.
  * Historial con estados vacío y de error y tarjetas resumidas; detalle de ruta (`RutaDetalleActivity`) con editar/eliminar en la toolbar y mapa OSMDroid en modo oscuro coloreado por inclinación, que se abre a pantalla completa (`MapaRutaActivity`) con zoom y botón de centrar.
  * Apunta al backend en Render por **https** (sin `usesCleartextTraffic`) con timeouts de 60 s.
  * Tests unitarios: lectura de tramas (`ConexionBle.Telemetria.desdeTrama()`), distancia Haversine y formatos.

* **Identidad visual y repo:**
  * Logo nuevo: icono de la app (con versión monocromo), logo del login, favicon y logo de la web, `logo.svg` y `README.md` del repositorio.
  * `CLAUDE.md`, este traspaso y skills en `.claude/skills/` (incluida `android-material3` y una guía de patrones UX).

* **Producto real (implementado el 09/12/2026, en el `commit 24`):**
  * Fotos (perfil, motos y rutas) en **Supabase Storage**, bucket público `fotos` (carpetas `perfiles/`, `motos/`, `rutas/`), subidas desde web y app.
  * Web: ojito para ver la contraseña, recuperar contraseña por correo (`/recuperar`, `/restablecer`, token SHA-256 de un solo uso, 30 min, máx. 3/hora), cuentas bloqueadas.
  * Panel `/admin` (rol ADMIN): resumen, usuarios (editar, rol, bloquear, enviar recuperación, eliminar), rutas (editar, borrar fotos, eliminar) y dispositivos (alta con serie+PIN, cambiar PIN, liberar, eliminar). Nunca se queda sin admins (`Inicializador`).
  * Motos y dispositivos: entidades `Dispositivo` y `FotoRuta`, `/motos` en web y `/api/motos`, `/api/dispositivos` en la API; ruta asociada a la moto (por `dispositivoSerie` al grabar o elegida al editar); estadísticas por moto.
  * Android: Mis motos (lista, detalle con estadísticas, formulario con foto), vincular dispositivo (escaneo `Trackify-*`, PIN validado por el servidor y emparejamiento BLE), conexión solo a dispositivos propios, fotos de ruta (máx. 5) en el detalle, foto de perfil subida al servidor, "¿Olvidaste la contraseña?" en el login.
  * Distribución: `/descargar` (redirige a la APK de GitHub Releases), QR en la landing y página `/privacidad`.

* **Verificación del correo al registrarse (12/12/2026, en el `commit 27`):**
  * La cuenta con correo y contraseña nace sin verificar (`Usuario.verificado`) y no puede entrar (web ni app) hasta pulsar el enlace (`/verificar?token=`, 24 h, un solo uso, máx. 3 envíos/hora; `VerificacionService`, `TokenVerificacion`).
  * Reenviar desde `/reenviar-verificacion` o desde la app. Registrarse con un correo sin verificar sustituye esa cuenta.
  * Google, el restablecer contraseña por correo, el admin y las cuentas anteriores cuentan como verificadas (Google además cambia la contraseña de una cuenta sin verificar). El admin ve "Sin verificar" en la lista de usuarios.
  * Diseño en `docs/superpowers/specs/2026-12-12-verificacion-email-design.md`.
* **Entrar directamente al verificar (13/12/2026, sin commitear):**
  * Web: al pulsar el enlace (`/verificar`) se abre la sesión y se va a `/bienvenida` (o `/panel` si ya la hizo), sin pasar por el login.
  * App (Android App Links): el enlace `https://trackify-sc4j.onrender.com/verificar?token=` se abre en `VerificarEnlaceActivity`, que llama a `POST /api/auth/verificar`, guarda la sesión y lleva al onboarding. Si Android no reconoce la app, el enlace abre la web y también se entra.
  * Android solo abre la app si la huella SHA-256 de la firma de la APK está en `/.well-known/assetlinks.json` (`AssetLinksController`, propiedad `app.android.huellas` en `application.properties`, separadas por comas; no son secretas). Ahora solo está la huella de la clave de release `trackify-upload.jks` (guardada fuera del repo en `OneDrive\Clave firma Trackify`, con su contraseña): la APK instalada desde Android Studio (firma de depuración) abre la web en vez de la app.
* **Correos por la API de Brevo (13/12/2026, en el `commit 28`):** Render en plan gratuito bloquea los puertos SMTP (25, 465, 587), así que con `BREVO_API_KEY` `CorreoService` envía por HTTPS a Brevo; sin ella sigue por Gmail SMTP (en local). Afecta a la verificación y a recuperar la contraseña.

### Hoja de ruta (plan acordado el 09/12/2026; fases 0–8 y parte web de la 9 hechas)

0. Actualizar este traspaso con el nuevo alcance.
1. Web: botón para mostrar/ocultar la contraseña en login y registro.
2. Fotos persistentes en **Supabase Storage** (bucket público `fotos`, ya creado) en vez de `uploads/`.
3. Recuperar contraseña por correo (token de un solo uso con caducidad, Gmail con contraseña de aplicación).
4. Panel de administración web (`/admin`): resumen global, usuarios (editar, bloquear, borrar, ascender/degradar), rutas y dispositivos; nunca puede quedarse sin admins.
5. Motos y dispositivos en backend y web: entidad `Dispositivo` (serie, hash del PIN, usuario, moto), moto en cada ruta, vincular/desvincular, estadísticas por moto.
6. Firmware: nombre `Trackify-XXXXXX` (MAC), PIN aleatorio en Flash, `BLESecurity` con PIN estático y reset con BOOT 10 s.
7. Android: Mis motos, vincular dispositivo, conexión solo a dispositivos propios, ruta asociada a la moto.
8. Fotos en las rutas (hasta 5 por ruta) en app y web.
9. Distribución: APK firmada en GitHub Releases con botón y QR en la landing y página `/privacidad` (Play Store descartada el 11/12/2026).

### Pendientes

* **Pruebas reales en moto** del flujo completo (grabación en segundo plano, reconexión BLE, subida a Render).
* **Hardware y montaje final:** caja estanca en la moto alimentada desde la batería (12V–14.5V) con fusible de 2A y convertidor Buck DC-DC a 5.0V (preferiblemente bajo llave de contacto).
* **Modo offline (opcional):** sincronizar más tarde las rutas que no se pudieron subir (ahora hay reintento, pero no cola persistente de rutas pendientes de subir).
* **Memoria del TFG:** redacción del documento (avance **por confirmar**).

### Descartadas (fuera del alcance del TFG)

* **Publicación en Play Store** (descartada el 11/12/2026): basta con la APK de GitHub Releases y el QR.
* **Red social y comunidad:** rutas públicas, feeds, seguidores o rankings.
* **Web como interfaz principal:** la interfaz principal sigue siendo el móvil; la web es un complemento para consultar las rutas desde el ordenador (aunque ya está completa).
* **Modificación del Anexo II y trabajo desde la red de la UHU.**

---

## 4. Tecnologías, arquitectura y base de datos

| Capa | Tecnologías y herramientas | Motivo de la decisión |
| --- | --- | --- |
| **Hardware embarcado** | **ESP32 (D0WD-V3)**, **MPU6050/6500** (I2C, pines 21/22, `0x68`), **GPS ATGM336H/NEO** (UART2, pines 16/17, 9600 bps), **Buck DC-DC 12V→5V + fusible 2A**, Arduino IDE (C++). | BLE nativo, doble núcleo y Flash (`Preferences`) a bajo coste. Sin SIM: delega Internet en el móvil. La calibración 3D permite montar el sensor en cualquier ángulo. |
| **Comunicación BLE** | **BLE GATT / UART** (`SERVICE_UUID: 6E400001-B5A3-F393-E0A9-E50E24DCCA9E`), trama CSV de 5 campos cada 200 ms. | Telemetría continua con bajo consumo y sin depender de cobertura móvil. |
| **App Móvil** | **Kotlin**, Android Studio, **Material Design 3**, **Retrofit + Gson**, `BluetoothGatt`, **OSMDroid** (mapas OpenStreetMap sin API key), **Coil** (imágenes), **Credential Manager** (Google), servicio en primer plano. | Control directo de BLE y permisos de Android 12+; despliegue en el móvil de pruebas (Xiaomi). |
| **Backend** | **Java 21**, **Spring Boot 4.0.0**, Spring Web, Spring Security (OAuth2 + JWT), Spring Data JPA (Hibernate 7.1.8), Lombok, Validation, Maven, IntelliJ IDEA. Tests con **H2**. | API REST JSON para Android y web Thymeleaf en el mismo proyecto; el móvil nunca conecta directo a la BD. |
| **Web** | **Thymeleaf**, CSS y JS propios (`trackify.css`, `trackify.js`), **Leaflet** (mapas), gráficas en `ruta.js`. | Consultar rutas desde el ordenador reutilizando los mismos datos. |
| **Despliegue** | **Render** (plan gratuito, Docker) en `https://trackify-sc4j.onrender.com/`. | Backend accesible desde cualquier red sin depender de la IP del PC. |
| **Base de Datos** | **PostgreSQL 17.6** en **Supabase** (región `aws-1-eu-west-3`), Transaction Pooler (puerto `6543`). | BD relacional gestionada sin coste y compatible con la generación de tablas de Hibernate (`ddl-auto=update`). |

### Estructura de la Base de Datos (Entidades JPA)

* **`usuarios` (`Usuario`):** `id`, `nombre`, `email` (único), `contrasenia` (BCrypt), `biografia`, `fotoURL`, `pais`, `onboardingCompletado`, `rol`; relaciones con `Ruta` y `Moto`.
* **`ruta` (`Ruta`):** `id`, `nombre`, `fecha`, `horaInicio`, `horaFin`, `descripcion`, `distanciaKm`, `duracionSegundos`, `velocidadMaxima`, `inclinacionMaxima`, `fotoURL`, `@ManyToOne` con `Usuario` y `@OneToMany(cascade = ALL)` con los puntos (con `@JsonIgnore` en el listado).
* **`datos` (`Datos`):** `id`, `latitud`, `longitud`, `velocidad`, `inclinacion`, `hora` (`LocalTime`), `@ManyToOne` con `Ruta`.
* **`moto` (`Moto`):** `id`, `marca`, `modelo`, `apodo`, `anio`, `cilindrada`, `color`, `potencia`, `fotoURL`, `@ManyToOne` con `Usuario`, `@OneToOne` con `Dispositivo`.
* **`dispositivo` (`Dispositivo`):** `id`, `serie` (única, 6 hex), `pinHash` (BCrypt), `notas`, `fechaAlta`, `fechaVinculacion`, `usuario` y `moto` (nulos si está libre).
* **`foto_ruta` (`FotoRuta`):** `id`, `url`, `fecha`, `@ManyToOne` con `Ruta` (máx. 5 por ruta).
* **`token_recuperacion` (`TokenRecuperacion`) y `token_verificacion` (`TokenVerificacion`):** `tokenHash`, `caduca`, `usado`, `usuario`.
* `usuarios` suma `bloqueado`, `verificado` (por defecto `true`) y `fechaRegistro`; `ruta` suma `moto` (opcional) y sus fotos.

---

## 5. Estado actual del código

* **Repositorio (`Trackify`):** en `C:\Users\Jaime\OneDrive\Trackify`, subido a `github.com/Jaimeaq11/Trackify` (rama `master`). Carpetas: `TrackifyBackend`, `AndroidStudio`, `ArduinoIDE`, más `README.md`, `logo.svg`, `CLAUDE.md` y este traspaso.

* **Backend:**
  * Desplegado en Render (`https://trackify-sc4j.onrender.com/`) y también arranca en local en el `8080` (`arrancar-servidor.bat` o Run Configuration de IntelliJ).
  * Variables de entorno: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CLIENT_ID`, `CLIENT_SECRET`, `REMEMBER_ME_KEY`, `SUPABASE_URL`, `SUPABASE_KEY` (clave service_role / secret), `MAIL_USERNAME` (remitente, verificado como *sender* en Brevo), `MAIL_PASSWORD` (contraseña de aplicación de Gmail, solo para SMTP en local), `BREVO_API_KEY` (envío en Render), `APP_URL`, `ADMIN_EMAIL`, `CONTRASENIA_ADMIN`, `APK_URL` (opcional) y `PORT` (solo en Render). Nunca en `application.properties`.
  * Los tests pasan sin Supabase (H2).

* **App Móvil:**
  * Compila y funciona en el Xiaomi de pruebas contra el backend de Render.
  * La carpeta `build` de Gradle va a `C:/AndroidBuilds/Trackify` para evitar bloqueos con OneDrive.

* **Hardware ESP32:**
  * Flasheado y probado en `ESP32-D0WD-V3` por `COM3`, enviando tramas de 5 campos por BLE. Falta el montaje definitivo en la moto.

* **Memoria del TFG:** solo existe el borrador del Anexo II; avance de la memoria **por confirmar**.

---

## 6. Problemas abiertos y siguientes pasos

### Problemas abiertos

1. **Render en plan gratuito:** el servidor se duerme por inactividad y la primera petición tarda (por eso los timeouts de 60 s en la app), y no deja salir correo por SMTP (de ahí Brevo).
2. **Suspensión de Supabase:** en el plan gratuito la BD se pausa tras 7 días sin actividad y hay que pulsar *Restore* en su panel.
3. **Repositorio dentro de OneDrive:** riesgo de conflictos en `.git` y bloqueos de archivos al compilar al alternar entre sobremesa y portátil.

### Siguientes pasos recomendados

1. **Generar la APK firmada con `trackify-upload.jks`** (Build → Generate Signed APK), **probar en el móvil** que el enlace del correo abre la app y entra, **probar la verificación y recuperar contraseña** en Render (`BREVO_API_KEY` ya puesta) y subir la APK nueva (la actual espera token al registrarse y no abre los enlaces).
2. **Configurar variables, flashear el firmware nuevo y probar** lo implementado el 09/12/2026.
3. **Publicar la APK firmada** en GitHub Releases (`trackify.apk`).
4. **Pruebas reales en moto y montaje del hardware** (caja estanca, fusible y Buck a 5V).
5. **Modo offline** (opcional): cola de rutas pendientes de subir.
6. **Sacar el repo de OneDrive** a una ruta local (ej. `C:\Proyectos\Trackify`) y sincronizar solo por GitHub.
7. **Redacción de la memoria del TFG.**

---

## 7. Mis preferencias de trabajo

* **Comunicación directa y práctica:** respuestas al grano, tono cercano e informal, con ejemplos concretos y sin rodeos teóricos.
* **Enfoque MVP y pragmatismo:** que el flujo principal funcione de forma limpia y estable antes de añadir complejidad; nada de sobreingeniería.
* **Evitar complejidad de bajo nivel innecesaria:** encapsular la fontanería (como los callbacks BLE de Android) y centrarse en la lógica propia, con código modularizado en funciones legibles.
* **Control explícito antes de editar archivos:** explicar qué archivos se van a modificar y por qué, esperar confirmación del plan completo y luego hacerlo todo seguido.
* **Entorno habitual:** desde casa, alternando entre PC de sobremesa y portátil con Windows, con IntelliJ IDEA (backend), Android Studio (app), Arduino IDE (ESP32) y asistentes IA (Claude Code, Antigravity).
