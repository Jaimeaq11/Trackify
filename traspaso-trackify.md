# Documento de Traspaso: El TumbóMetro / Trackify (TFG)

> Última actualización: 30/12/2026 (**`v1.7` publicada**, con todo lo fusionado hasta el `commit 99`; curvas de cada ruta (PR #17) y compartir la ruta como imagen y GPX (PR #16), fusionados; rutas sin conexión, aviso de moto y km por mes en la web fusionados y desplegados (PR #15); **dispositivo probado en moto el 28/12/2026, sin cortes y con la inclinación creíble**, ver "Salida a Berrocal del 28/12/2026"; moverse por la app mientras se graba; PR #3 del giróscopo fusionado y releases `v1.5` y `v1.6` publicadas, con el error de medición, arreglado después en el `commit 89`; rediseño de la web fusionado (PR #12); rediseño de la app fusionado (PR #10 y #11); bloque 1 de mejoras de la app fusionado (PR #5); selector Móvil / Dispositivo en Telemetría fusionado (PR #6); bloque 2, paradas, fusionado y desplegado (PR #7); bloque 3, rutas y estadísticas, fusionado y desplegado (PR #8); bloque 4, recorte de foto, fusionado (PR #9); modo claro y Ajustes fusionados (PR #4) y publicados en la release `v1.4`; giróscopo del ESP32: tras los 90° de la primera salida lleva un control con el rumbo del GPS y un tope de 55°, sin probar en moto; RLS activado en todas las tablas de Supabase tras el aviso de vulnerabilidad; flujo de ramas y PRs con tests del backend en GitHub Actions; commit 31: cambiar la contraseña cierra las sesiones, ya probado en el móvil; modo móvil de captura fusionado en `master` (PR #1) y publicado en la release `v1.2`; arreglos menores del modo móvil fusionados (PR #2) y publicados en la release `v1.3`; falta la prueba en moto; aviso de 10 km/h con el móvil, número en directo suavizado y en grados enteros, y envío BLE del ESP32 a 50 ms, probados parados en el Xiaomi; falta verlos en moto).

## 1. Idea de la app, objetivos, usuarios y alcance

**El TumbóMetro** (renombrado posteriormente en el repositorio, la app Android, el backend y el dispositivo Bluetooth como **Trackify**) es un sistema de telemetría para motoristas que mide en tiempo real el ángulo de inclinación ("tumbada"), la velocidad y la posición GPS mediante un dispositivo físico embarcado en la moto, envía los datos por Bluetooth Low Energy (BLE) a una aplicación móvil y los almacena en la nube para su consulta posterior desde el móvil o desde la web. De forma informal, el proyecto se resume como una aplicación para registrar rutas en moto y comprobar cuánto se inclina en cada curva.

* **Objetivos del proyecto:**
  * Capturar telemetría física en tiempo real desde la motocicleta (inclinación 3D, velocidad y coordenadas GPS) mediante un microcontrolador conectado a la batería de la moto.
  * Gestionar la grabación de rutas desde una aplicación móvil Android como interfaz principal, tolerante a zonas sin cobertura al acumular los puntos en local durante el trayecto y subirlos al finalizar.
  * Autenticar usuarios de forma segura y persistir sus rutas y puntos de telemetría en una base de datos relacional en la nube a través de una API REST.
  * Permitir que cada piloto consulte su historial de salidas, métricas y récords personales, tanto en el móvil como en la web.

* **Usuarios objetivo:**
  * Motoristas particulares registrados en la plataforma; cada usuario accede únicamente a sus propios datos, rutas y estadísticas.

* **Alcance (ampliado el 09/12/2026, ajustado el 11/12/2026 y el 14/12/2026):** aplicación completa y funcional para la defensa del TFG, repartida como APK firmada en GitHub Releases y, **desde el 14/12/2026, también camino de Play Store** (ver "Modo móvil de captura"). La gestión de usuarios y dispositivos se mantiene como diseño preparado para varios usuarios, probado con un único prototipo, y no se amplía más.
  * **Dos modos de captura (decidido el 14/12/2026, entra en el TFG):** con el dispositivo Trackify en la moto (BLE) o **solo con el móvil** (GPS y sensores del teléfono), para que cualquiera pueda usar la app sin hardware. El backend recibe la ruta igual en los dos casos.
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
  * **Tumbada con giróscopo** (17/12/2026, rama `feature/giroscopio-esp32`): la misma fórmula que el modo móvil, `asin(velocidad GPS × giro alrededor de la gravedad aparente / g)`, con el MPU6050 a 50 lecturas/s (acelerómetro y giróscopo a la vez, filtro interno de ~44 Hz), los mismos filtros (`ALFA_GIRO` 0,15, `ALFA_ACELEROMETRO` 0,1) y 0 por debajo de 10 km/h. El error del giróscopo se mide ~1 s al encender (moto quieta; en el prototipo sale ~6 °/s en un eje) y, cuando el GPS ve la moto parada 2 s, se usa la media de esas paradas. No necesita calibrar: da igual cómo vaya montado. Flasheado y probado parado (arranca, mide el error, manda 0 sin velocidad); falta verlo en moto. Ojo: parado siempre da 0, así que ya no se puede probar inclinándolo en la mesa; por eso la app avisa "La inclinación se mide a partir de 10 km/h" también con el dispositivo conectado (grabando o no).
  * **Control contra lecturas absurdas** (22/12/2026): la tumbada del giróscopo no puede separarse más de 15° (`MARGEN_GPS_GRADOS`) de la que sale del cambio de rumbo del GPS, ni pasar de 55° (`TUMBADA_MAX_GRADOS`). El comando `GIRO` del Monitor Serie saca el giro en crudo 5 veces por segundo (CSV) para buscar la causa. Flasheado; probado en mesa (22/12/2026, 5 min quieto): el error al arrancar sale 5,88 / -1,97 / -0,65 °/s y luego el giro se queda a menos de 0,1 °/s de cero, sin desviarse, **pero entre los segundos 35 y 42 hubo saltos de hasta 65 °/s sin que nadie lo tocara** (causa sin saber: conexión del MPU, lectura I2C fallida, que `leerIMU()` no comprueba, o un golpe en la mesa). Registro repetido el 23/12/2026 (5 min): el giro vertical no se mueve de ±0,3 °/s; vuelven saltos en los otros dos ejes pero más pequeños (máx. 16 °/s), sueltos y de media cero, y coinciden con cambios en el acelerómetro, así que no explican los 90°. Tercer registro con la placa en el suelo (5 min): limpio, ningún eje pasa de ±0,23 °/s, así que los saltos eran golpes en la mesa (se estaba tecleando en ella en el segundo registro); el sensor quieto está bien. `medirSesgoArranque()` ya no se fía si se está moviendo: usa el error guardado y, si no hay, repite hasta 5 veces. El control con el GPS no se ha podido probar (sin señal dentro de casa). Falta en moto.
  * **Cálculo nuevo de la inclinación** (24/12/2026, `commit 89`; sin probar en moto): sustituye a los filtros `ALFA_*` y al control de 15° de arriba, y es el mismo en la app (`EstimadorTumbada`, en `CalculoTumbada.kt`). Mediana de medio segundo contra los golpes, suavizado que crece con la velocidad, error del sensor aprendido con el GPS cuando ve recta, y límite: lo que ha visto el GPS en los últimos segundos más 15°, con tope de 55°.
    * Con rutas simuladas (`EstimadorTumbadaTest`): en recta a 125 km/h con golpes, 9° de máxima (el método antiguo daba 90°, como en la ruta real); una curva de 35° marca 34° y una rápida de 25° a 110 km/h, 24°. A cambio, va algo más de medio segundo por detrás en curvas enlazadas.
    * Calibración: el error del giróscopo bueno se guarda en Flash (`gx`, `gy`, `gz`); al arrancar solo se mide si está quieto y, si no, usa el guardado. También se vuelve a medir en las paradas.
    * Comando `REINICIOS` del Monitor Serie: los últimos 20 arranques con motivo y hora UTC, para saber por qué se corta en marcha. Comprobado en mesa.
  * **La calibración vuelve a contar** (24/12/2026, `commit 89`; calibrado en la moto y probado el 28/12/2026): con los dos pasos hechos, `mezclarTumbada()` suma lo rápido que se tumba la moto (giróscopo, eje delantero sacado de la calibración) y lo corrige en unos 2 s con velocidad × giro. Es la idea del estudio de la TU Dresden con móviles (IMC 2020, error medio de unos 2°). La fuerza centrífuga no lo engaña porque el acelerómetro no se usa para medir el ángulo.
    * En rutas simuladas, el error medio en curvas enlazadas baja de 12° a 1°; en curva larga, de 2,9° a 1,6°. Con la calibración 8° torcida sigue mejorando. Empeora algo con baches que balancean la moto (14° de máxima en recta en vez de 11°) y sin GPS.
    * Sin calibrar, o si en marcha la vertical no cuadra con la calibrada (más de 25°, el aparato se ha movido), mide como el cálculo de arriba. No detecta que se haya girado sobre sí mismo en horizontal: al moverlo hay que recalibrar.
    * El modo móvil sigue sin calibrar, para poder llevarlo en el bolsillo.
  * Calibración en 2 pasos (`C1` moto recta, `C2` inclinada a la derecha) persistida en Flash (`Preferences`), con confirmación `CAL_OK` / `CAL_ERR` hacia la app. Se hace una vez, con el aparato ya fijo en la moto.
  * GPS por UART2 con `TinyGPSPlus`.
  * Identidad por dispositivo: se anuncia como `Trackify-XXXXXX` (6 hex sacados de la MAC = **serie**), PIN de 6 cifras aleatorio guardado en Flash, `BLESecurity` con PIN estático y características cifradas (MITM). Comando serie `INFO` para ver serie y PIN; mantener BOOT 10 s borra emparejamientos y genera PIN nuevo.
  * Servidor BLE UART que envía cada 50 ms (20 por segundo, para que la aguja de la app vaya fluida; antes 200 ms; flasheado y comprobado el 17/12/2026) una trama CSV de 7 campos (`lat,lon,vel,inclinacionActual,maxInclinacion2s,satelites,hdop`; los dos últimos, desde el 24/12/2026, ya flasheado) con el pico de inclinación de cada tramo de 2 s.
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
  * Estética actual (rediseño del 22/12/2026, PR #12): el mismo estilo que la app (azul del logo, tarjetas, Figtree, claro y oscuro, sin aurora ni cristal), con Ajustes (`/ajustes`) y landing nueva. Detalle más abajo en Pendientes y en la skill `diseno-web-trackify`.
  * Controladores en `controllers/web/` (`PublicoController`, `RutasController`, `PerfilController`, `ModeloComun`).

* **App Móvil Android (`com.example.trackifyandroidstudio`, carpeta `AndroidStudio`):**
  * Kotlin + Material Design 3 con modo oscuro (por defecto) y claro, navegación inferior con `TelemetriaFragment`, `HistorialFragment`, `EstadisticasFragment` y `PerfilFragment`. Snackbars, iconos Material y formato común de fechas/km/duración/inclinación (`Formato.kt`).
  * Login y registro (correo o Google con Credential Manager, `GoogleAuthHelper`); tras registrarse con correo, diálogo "revisa tu correo" con botón "Abrir correo" (abre la app de correo del móvil) y en el login aviso con "Reenviar" si la cuenta no está verificada (`VerificacionCorreo`). El enlace del correo abre la app (`VerificarEnlaceActivity`, App Links) y entra sin contraseña. Sesión y JWT en `SessionManager`; si el token caduca se cierra sesión y vuelve al login (salvo al guardar una ruta, para no perderla).
  * Onboarding tras el registro (`OnboardingActivity`) y edición de perfil a pantalla completa (`EditarPerfilActivity`), con recorte de foto (ver bloque 4) y foto de Google cargada con Coil.
  * Perfil con foto, datos, descripción y Mis motos (las estadísticas tienen su pestaña).
  * **Ajustes** (`AjustesActivity`, ⚙️ en Perfil; 18/12/2026, `commit 53`, PR #4 fusionado en `master`; para la `v1.4`, `commit 54`, versionCode 4, sin el giróscopo del ESP32, que entró después con el PR #3): modo oscuro, pantalla encendida al grabar, permisos y batería (ajustes de Android de la app), calibrar sensor, cambiar contraseña (web), cerrar sesión, política de privacidad, versión y eliminar cuenta escribiendo `ELIMINAR`. Se guardan en el móvil (`Ajustes.kt`, aparte de la sesión). Los colores claros están en `values/colors.xml` y los oscuros en `values-night/colors.xml`; el mapa y el medidor también cambian. La barra de estado va del color del fondo (antes azul). Diseño en `docs/superpowers/specs/2026-12-18-ajustes-modo-claro-design.md`.
  * Calibración guiada en su propia pantalla (`CalibracionActivity`).
  * **BLE y grabación desacoplados de las pantallas:** `ConexionBle` (escaneo, permisos, MTU 128, reconexión automática si se pierde la señal o se apaga el Bluetooth) y `GrabacionRuta` (puntos, cronómetro con reloj del sistema, distancia Haversine sin sumar metros falsos parado o sin GPS).
  * **Servicio en primer plano** (`GrabacionService`) con notificación y cronómetro: la grabación sigue con la pantalla apagada o la app cerrada. La ruta se guarda en disco mientras se graba y se recupera al reabrir la app (sigue grabando, o queda pendiente si pasaron más de 30 min). El botón atrás manda la app a segundo plano.
  * Telemetría con un solo botón principal (Iniciar/Finalizar), deshabilitado sin dispositivo; al finalizar se puede nombrar, describir o descartar la ruta, con reintento si falla la subida.
  * Historial con estados vacío y de error y tarjetas resumidas; detalle de ruta (`RutaDetalleActivity`) con editar/eliminar en la toolbar y mapa (claro u oscuro) coloreado por inclinación, que se abre a pantalla completa (`MapaRutaActivity`) con zoom y botón de centrar.
  * Dirección del backend según la versión (`BuildConfig.URL_SERVIDOR` en `build.gradle.kts`): **release** → Render por **https**; **debug** (el ▶ de Android Studio) → servidor local del PC donde se compila, que se elige solo por el nombre del equipo (sobremesa `192.168.1.45`, portátil `192.168.1.41`, puerto 8080). El `http` solo se permite en debug y solo a esas dos IP (`src/debug/res/xml/network_security_config.xml`); release exige `https`. Timeouts de 60 s.
  * Tests unitarios: lectura de tramas (`ConexionBle.Telemetria.desdeTrama()`), distancia Haversine y formatos.

* **Arreglos de la app, bloque 1 (19/12/2026, `commit 56`, PR #5 fusionado en `master`, release `v1.5`):** diseño en `docs/superpowers/specs/2026-12-19-arreglos-app-design.md`.
  * Icono de chip para el dispositivo (app y web); la moto solo sale para hablar de motos. Ficha de la moto con una línea por dato.
  * Un solo estilo para los títulos de sección (`TextAppearance.Trackify.Seccion`) y para los botones verdes (`Widget.Trackify.Button.Tonal`, con borde en modo claro). Botones de los diálogos con colores comunes (`Dialogos.kt`): rojo lo que hace perder algo y "Guardar" relleno. "Notas" pasa a "Descripción" (app y web).
  * Varias fotos de una vez en una ruta, con "Subiendo 2 de 4…" y reintento solo de las que fallen.
  * Las rutas del mismo día salen por hora, la más reciente primero (`RutaRepository`, app y web). La serie del dispositivo se guarda en disco con la ruta, así una ruta recuperada no se queda sin moto.
  * Probado en el Xiaomi (claro y oscuro) contra un servidor local en memoria. Con el ESP32: una ruta recuperada tras matar la app, sin Bluetooth, se guarda con su moto.

* **Selector Móvil / Dispositivo (19/12/2026, `commit 57`, PR #6 fusionado en `master`, release `v1.5`):** en Telemetría, encima de Iniciar, se elige con qué se graba (`EleccionFuente.elegida`) y se recuerda en el móvil (`Ajustes.origenElegido`). Sin dispositivo vinculado, el suyo sale deshabilitado; con él elegido y sin conectar, el botón principal es "Conectar dispositivo". Con la ruta en marcha no se puede cambiar, y al empezar con el móvil se desconecta el ESP32. Probado en el Xiaomi con el ESP32: conectar y grabar con él, y grabar con el móvil estando conectado.

* **Paradas (bloque 2, 19/12/2026, `commit 59`, PR #7 fusionado en `master`, release `v1.5`):** diseño en `docs/superpowers/specs/2026-12-19-paradas-design.md`.
  * `DetectorParadas` (app, sin nada de Android): es parada tras 2 min sin llegar a 10 km/h, 2 min sin datos del ESP32 (sin corriente) o 10 min sin GPS (garaje; un túnel no cuenta). Sigue sola al mantener 10 km/h durante 2 s.
  * En la parada se guarda un punto por minuto y el cronómetro se queda quieto (se descuenta desde que empezó, así que baja 2 min al detectarla). Telemetría y la notificación dicen "Ruta en pausa" y qué no apagar. Cerrada la app en plena parada, la ruta se puede reanudar hasta 6 h después.
  * Con el ESP32 sin conexión se mantiene despierto el móvil para volver a buscarlo, con 30 s de descanso entre búsquedas durante la parada.
  * `ruta.duracionSegundos` es el tiempo en marcha y `ruta.duracionTotalSegundos` (opcional) el total, que sale en pequeño en el detalle (app, web y admin) y al guardar si hubo paradas.
  * El servidor guarda los puntos en lotes de 500 (`RutaService.guardar`, `JdbcTemplate`), todo o nada.
  * Probado en el Xiaomi contra un servidor local en memoria: la pausa con el móvil (GPS de pruebas) y con el ESP32 (sin Bluetooth 2 min, y quitándole la corriente en plena pausa: reconecta en unos 5 s), y recuperar la ruta tras matar la app en plena pausa. Falta ver en moto que sigue sola al arrancar y guardar una ruta contra Supabase (los lotes solo están probados con H2).

* **Rutas y estadísticas (bloque 3, 19/12/2026, `commit 61` y `62`, PR #8 fusionado en `master`, release `v1.5`):** diseño en `docs/superpowers/specs/2026-12-19-rutas-estadisticas-design.md`.
  * Cuarta pestaña, Estadísticas: totales (rutas, distancia, en marcha, media por ruta) y cinco récords que abren su ruta (las dos tumbadas, una al lado de la otra), de siempre o de un año o mes, y una gráfica de barras con los km por mes, o por día si se elige un mes (`GraficaKm`). Se calculan en el móvil (`EstadisticasRutas`).
  * Mis rutas con buscador sin tildes y filtros por fechas (7 días, 30 días, 3 meses, último año o elegirlas), moto y origen, más el orden (`FiltroRutas`). En la web, lo mismo en `trackify.js`; ya no recarga la página al elegir moto.
  * Hasta 3 fotos en pequeño y "+2" en cada ruta (app y web). Al subir una foto el servidor guarda además una copia de 300 px (`Miniatura`, carpeta `rutas/mini/`, columna opcional `foto_ruta.mini_url`); las fotos antiguas y las WEBP usan la original.
  * Tumbada izquierda y derecha en grande ("← 41,5°", "38,0° →") en el detalle de ruta, cada moto, el perfil web y los récords del Panel.
  * Al tocar una foto de la ruta se abre a pantalla completa (`VisorFotosActivity`, `FotoZoom`): deslizar para pasar, zoom con dos dedos o doble toque, y papelera para eliminarla. Sustituye a la ventana con "Cerrar / Eliminar", que salía vacía.
  * La app se pone en español aunque el móvil esté en otro idioma (`TrackifyApp.ponerEnEspaniol`), para que el calendario y demás piezas de Android no salgan en inglés.
  * Las fotos de la cámara subidas desde la app ya no salen giradas (`SubidaFotos` aplica el giro EXIF antes de comprimir).
  * Probado en el Xiaomi contra un servidor local en memoria (claro y oscuro, filtros, récords, gráfica y, en el visor, borrar la foto de en medio, la última, la única y sin conexión) y en el navegador (escritorio y tamaño móvil). Con Supabase de verdad, el 19/12/2026: dos fotos subidas desde la app guardan su copia pequeña (322 KB → 45 KB y 114 KB → 28 KB).

* **Recorte de la foto de perfil (bloque 4, 19/12/2026, `commit 63`, PR #9 fusionado en `master`, release `v1.5`):** diseño en `docs/superpowers/specs/2026-12-19-recorte-foto-design.md`.
  * Círculo fijo y se mueve la foto (`RecorteFotoActivity`, `RecorteFotoView`; las cuentas, con tests, en `EncuadreFoto`). `SelectorFotoPerfil` une el selector de Android y el recorte para Editar perfil y la bienvenida. Se quitó la librería `android-image-cropper`.
  * Probado en el Xiaomi (claro y oscuro, girar el móvil a mitad, foto rota, cancelar) y guardando contra un servidor local en memoria. El zoom con dos dedos, aquí y en el visor de fotos, probado el 20/12/2026 con gestos simulados: amplía y vuelve a su tamaño (Android no empieza a contar hasta que los dedos están a unos 2,7 cm).

* **Rediseño de la app (20/12/2026, commits 65–68, PR #10 fusionado en `master`, release `v1.5`):** estilo "A + B" (blanco y negro, letra Figtree, números grandes, trazadas coloreadas). Cómo se ve y dónde va cada cosa, en la skill `diseno-trackify`; maquetas en <https://claude.ai/artifact/23UVz7FDimLeEmQqRmGPva>.
  * Pestañas Grabar, Rutas, Datos y Perfil. Mis motos está dentro de Perfil; calibrar, en la ficha de la moto; Ajustes se reparte en Ajustes, Cuenta y Acerca de. Guardar ruta y Editar ruta son pantallas completas.
  * La moto se pide en la bienvenida (se puede dejar en blanco) y ya no al iniciar la ruta. Marca y modelo se autocompletan con una lista que va en la app (`assets/motos.txt`, `CatalogoMotos`, `CamposMoto`); lo que no esté se escribe a mano.
  * Rutas con minimapa: el listado manda una trazada reducida (`Trazada`) y cada punto guarda su lado (`Lado`, columna opcional en `datos`).
  * Gráfica de la ruta en unas 40 barras con el máximo de cada tramo, que se amplía con dos dedos o doble toque (`GraficaRuta`).
  * Probado en el Xiaomi contra un servidor local en memoria, en claro y oscuro y con la letra al 130 %: bienvenida, login, grabar con el móvil (parado), guardar, rutas, detalle, datos, perfil, motos y ajustes.

* **Segunda vuelta del rediseño de la app (22/12/2026, PR #11 fusionado en `master`, release `v1.5`):** azul del logo como color principal (oscurecido en claro), tarjetas en Rutas, detalle, Perfil, moto, Datos, Ajustes, Cuenta y Acerca de; iconos de los botones centrados. Grabar antes de salir ya no enseña un 0° y "Dispositivo" se puede elegir aunque no haya ninguno. La gráfica de la ruta es una línea con ejes y tiradores para ampliar; la trazada y la distancia se cortan donde no hubo GPS o hay un salto de más de 0,5 km (`Tramos.kt`). Datos tiene Resumen y Récords. Compila y pasan los tests (111). Probado el 22/12/2026 en el Xiaomi contra un servidor local en memoria: claro, oscuro y letra al 130 %, grabar y guardar con el móvil (parado) y la gráfica con el dedo y los tiradores. Tras probarlo Jaime, el mismo día: nada se mueve en Grabar al cambiar de origen, el mapa del detalle encoge al bajar y se queda a tres cuartos sobre la gráfica, unidades y meses con nombre en las gráficas, un periodo por apartado en Datos, sin "Sin dispositivo" en la moto y animaciones (barra deslizante, cascada, barras que crecen); visto en el Xiaomi en oscuro. Jaime ha probado el ampliar con dos dedos (va bien) y el ESP32 en moto, que sigue dando inclinaciones raras (es cosa del firmware, rama `feature/giroscopio-esp32`, PR #3). **Falta:** repasar estos últimos cambios en claro y con letra al 130 %.

* **Moverse por la app mientras se graba** (23/12/2026, PR #13 fusionado, release `v1.6`): diseño en `docs/superpowers/specs/2026-12-23-grabar-y-navegar-design.md`.
  * Grabar se minimiza (flecha o atrás) y en las cuatro pestañas sale una pestañita con estado, tiempo, km, volver y descartar. Con la ruta sin terminar no se puede cerrar sesión, eliminar la cuenta ni tocar el dispositivo que graba.
  * "Conectar dispositivo" abre un pop up (buscando, o el motivo del fallo con Reintentar); conectado sale el icono de Bluetooth; en marcha, si se pierde, "Reconectando…" en gris sin pop up.
  * Probado en el Xiaomi con el móvil y con el ESP32 contra un servidor local en memoria. La línea "Reconectando…", vista el 24/12/2026 apagando y encendiendo el Bluetooth del móvil.

* **Pop ups de espera** (24/12/2026, `commit 84`, release `v1.7`): diseño en `docs/superpowers/specs/2026-12-24-popups-espera-design.md`.
  * Al pulsar Iniciar, con el móvil o con el dispositivo, "Buscando ubicación…" hasta que el GPS tenga señal (`BusquedaUbicacion`); la ruta empieza sola, o antes con "Empezar sin GPS". Al guardar, "Guardando ruta…" y "Subiendo foto 2 de 4…". Los tres pop ups (con el de conectar) usan `DialogoEspera`.
  * Ondas en el icono mientras se busca (`OndasView`).
  * En marcha, "Esperando señal GPS…" sale también con el dispositivo.
  * **Tiempo total** (con paradas), solo si hubo alguna: grabando, en pequeño bajo el tiempo; al guardar, en el detalle y en Datos, y en el detalle y el Panel de la web, en una fila de tres datos iguales: En marcha, Parado y Total (`tiemposConParadas`; `commit 87`). El detalle del admin sigue con el total en pequeño. Vista en el navegador (claro, oscuro y ancho de móvil) y en el Xiaomi con rutas inventadas (oscuro, y claro con letra al 130 %). Media, récords y orden usan el tiempo en marcha.
  * Corregido: con el móvil, una ruta empezada sin señal guardaba la última posición de la ruta anterior.
  * Notificación (`commit 85`): el cronómetro es el tiempo total y sigue corriendo en las paradas; en ellas el texto dice también el tiempo en marcha. Vista en el Xiaomi, también bloqueado: no salta al entrar en pausa.
  * Corregido (`commit 85`): la ruta se guardaba con la fecha y la hora de fin del momento de guardar, así que una que cruzara la medianoche salía con el día siguiente y mal ordenada. Ahora se apuntan al iniciar y al finalizar (`GrabacionRuta.horario`). Probado en el Xiaomi contra un servidor local en memoria: ruta empezada "ayer" a las 23:43, cerrando la app antes de guardar.
  * Probado en el Xiaomi grabando con el móvil (también con GPS real) y en el navegador, contra un servidor local en memoria. Con el ESP32 (24/12/2026): buscar ubicación, perder la conexión mientras busca, empezar sin GPS, perderla en ruta (vuelve sola en unos 2 s), pausa a los 2 min con "Total" y guardar con su moto.

* **Que la ruta no se corte: batería y cierre de la app** (24/12/2026, `commit 85`, release `v1.7`):
  * Al iniciar con el ahorro de batería puesto, pop up "Tu ruta se puede cortar" (`AhorroBateria`): "Cambiar ajuste" abre la pantalla de batería (en Xiaomi, directamente la de Trackify; en otras marcas, los ajustes de la app) y al volver la ruta empieza sola. Con "Empezar igualmente" no se repite y queda una línea con "Arreglar" sobre el botón. Xiaomi tarda ~1 s en aplicar el cambio, por eso se mira durante 3 s al volver.
  * Último paso nuevo en la bienvenida, "Deja el móvil listo": ubicación, notificaciones y batería. Se puede saltar.
  * La notificación dice que no se cierre la app y que la pantalla se puede apagar. En el Xiaomi, deslizar la app para quitarla no corta la grabación, pero "limpiar todo" la mata en 0,1 s: entonces sale "La grabación se ha parado" y al abrir la app la ruta sigue.
  * Probado en el Xiaomi con el móvil (claro, oscuro y letra al 130 %) y con el ESP32 (aviso de batería, deslizar la app, un minuto con la pantalla apagada sin huecos y recuperar la ruta tras cerrarla a la fuerza), contra un servidor local en memoria. **Falta:** otras marcas.

* **Copia de seguridad de Google sin la sesión** (24/12/2026, `commit 86`, release `v1.7`; no va en la APK `trackify-1.6-bateria-firmada.apk`): Android copiaba todos los datos de la app en la cuenta de Google y al reinstalar se entraba sin iniciar sesión. Ahora quedan fuera la sesión y la ruta a medias (`backup_rules.xml` para Android 11 o anterior, `data_extraction_rules.xml` para 12+, también al pasar a un móvil nuevo); los ajustes sí se copian. Si se crea otro archivo con datos de la sesión, añadirlo a los dos. Probado en el Xiaomi con la app de pruebas: copia, desinstalar e instalar, y pide iniciar sesión.

* **Icono de origen y moto en Rutas** (24/12/2026, `commit 87`, release `v1.7`): el rediseño los había quitado de la tarjeta. Vuelve el icono de móvil o chip delante de la fecha y, si hay rutas de más de una moto, su nombre detrás. El icono del móvil lleva ahora una muesca arriba, también en el selector de Grabar. Probado en el Xiaomi con rutas inventadas: claro, oscuro y letra al 130 %.

* **Gráfica de inclinación: izquierda arriba y derecha abajo** (24/12/2026, `commit 89`, release `v1.7`): la ruta avanza hacia la derecha de la pantalla, así que la izquierda del piloto queda arriba. En la app (`GraficaRuta`) y en la web (`ruta.js`). De paso, la web no recibía el lado de cada punto y nunca enseñaba las curvas a la izquierda: ahora `/rutas/{id}/trazada` lo manda. Vista en el Xiaomi (claro) y en el navegador (oscuro) con una ruta inventada.
  * Solo las rutas 49 y 50 no guardan el lado y salen solo hacia arriba. Son de la cuenta de Pedro y se quedan (decidido por Jaime); la 50 es además la referencia para comparar el GPS en Berrocal.

* **Calibrar, más fácil de encontrar** (26/12/2026, `commit 90`, release `v1.7`): con el dispositivo conectado y sin calibrar, en Grabar sale "Dispositivo sin calibrar · Calibrar"; y el botón de la ficha de la moto lo conecta si hace falta (`ConectorDispositivo`) y abre la calibración.
  * Lo de "calibrado" lo apunta el móvil con las respuestas del ESP32 (`Calibrados`), que no dice si lo está: en otro móvil, o si se calibró con una versión anterior, sale el aviso hasta calibrar otra vez. Al vincularlo a una moto se vuelve a pedir.
  * Probado en el Xiaomi con el ESP32 (claro, oscuro y letra al 130 %) contra un servidor local en memoria. **Falta** ver que el aviso se quita al calibrar de verdad (probado poniendo el dato a mano).
  * Pantalla de calibrar: ya no enseña el ángulo (parado, el firmware manda siempre 0° y decía "Inclina más" aunque estuviera bien) y un paso solo se da por hecho si el ESP32 lo confirma; sin respuesta en 5 s pide repetirlo (antes, a los 1,5 s lo daba por bueno). Probado con el ESP32: paso 1, paso 2 sin inclinar (lo rechaza) y perder la conexión a mitad. **Falta** el paso 2 bueno, inclinándolo de verdad, y ver el aviso de "no ha contestado".
  * Dibujo animado en los dos pasos (`GuiaCalibracionView`): piloto en moto visto desde atrás, recto en el paso 1 e inclinándose a la derecha en el paso 2, con la franja de 15° a 30°. Diseño en `docs/superpowers/specs/2026-12-26-animacion-calibrar-design.md`. Probado en el Xiaomi en claro, oscuro, letra al 130 % y sin animaciones.

* **Móviles antiguos o sin giróscopo** (26/12/2026, `commit 91`, release `v1.7`): sale de probar la app en una tablet Huawei con Android 8 y sin giróscopo, contra un servidor local en memoria.
  * **Batería:** en Android 11 o inferior (menos Xiaomi) se abre la lista de optimización de batería de Android, porque en la ficha de la app de Huawei no se puede quitar (`AhorroBateria.seQuitaEnLista`). Probado: se quita y el aviso desaparece.
  * **Teclado:** ya no se abre solo al entrar en una pantalla con campos o al volver a Rutas (`stateHidden` en el manifest).
  * **Sin giróscopo:** Grabar dice que ese móvil no puede medir la inclinación, sale "Esperando señal GPS…" y las máximas sin medir son "—" (`Formato.maxima`; en la web siguen en 0,0°). Los datos van al ritmo del acelerómetro, para que se note si se pierde el GPS.
  * **Ubicación apagada grabando con el móvil:** se quedaba en "Grabando" sin registrar nada; ahora avisa al momento ("Activa la ubicación del móvil para grabar") y sigue sola al encenderla (`SensoresMovil.lista`).
  * Comprobado en el Xiaomi con la app de pruebas: teclado, aviso de batería, grabar, guardar y detalle, y apagar la ubicación en plena ruta. **Falta**, sin giróscopo, perder el GPS en plena ruta (en la tablet, al aire libre).
  * Arreglado el 27/12/2026 (`commit 94`): títulos finos (Android 8 no aplica los grosores de la letra variable; lleva archivos fijos), sombra de la barra muy marcada y login cortado en horizontal (dos columnas). Visto en la tablet, y el login en horizontal también en el Xiaomi, que por lo demás sigue igual.

* **Mapa nuevo, OpenFreeMap con estilo propio** (26/12/2026, `commit 92`, PR #14, release `v1.7`): diseño y alternativas en `docs/superpowers/specs/2026-12-26-mapa-openfreemap-design.md`.
  * Gratis y sin clave. Claro y oscuro, el mismo en la app y en la web; los colores se cambian en `herramientas/generar-estilo-mapa.py`, que genera los JSON de las dos.
  * App: MapLibre en vez de osmdroid (archivada). La APK pasa de unos 7,6 a unos 14,7 MB.
  * Probado en el navegador contra un servidor local en memoria: claro, oscuro, ancho de móvil, ruta con hueco sin GPS, ruta sin moverse y el mapa general. En el Xiaomi (claro, oscuro y letra al 130 %): detalle, mapa ampliado, gráfica con su punto en el mapa, ruta con hueco sin GPS, ruta sin moverse y Guardar ruta. En rutas largas la app pide un nivel más de detalle (`setTileLodZoomShift`): si no, no salían las carreteras locales. Sin internet se ve la trazada sobre fondo liso y el mapa aparece solo al volver la conexión. Pasan los tests.

* **Grabar, antes de salir, con el mapa y tu posición** (26/12/2026, `commit 92`, PR #14, release `v1.7`): sustituye al semicírculo, que ahí nunca marcaba nada; en marcha sigue igual.
  * Con el dispositivo elegido, el punto sale de su GPS y no se pide la ubicación del móvil (`commit 93`): "Conecta el dispositivo…" y "Esperando la señal GPS del dispositivo…". Así se ve si ya tiene señal antes de salir.
  * Con el móvil, `PosicionActual` (GPS y red del móvil, solo para el mapa; se para al salir de la pestaña, apagar la pantalla o empezar la ruta). Sin permiso o con la ubicación apagada, "Activar" en el sitio del mapa.
  * De paso, corregida la política de privacidad: decía que la ubicación del móvil solo era para el Bluetooth.
  * Probado en el Xiaomi con GPS simulado: permiso, ubicación apagada, cambiar a Dispositivo, iniciar, minimizar y descartar. Y en casa con GPS real: con el móvil (el del mapa se para al apagar la pantalla) y con el dispositivo, con la ubicación del móvil apagada.

* **Huecos sin GPS y aviso de señal perdida** (27/12/2026, `commit 94`, release `v1.7`):
  * La línea se corta donde no hubo GPS o hay un salto de más de 0,5 km, también en los minimapas (app y web), el detalle y el mapa general de la web. En `ruta.trazada`, dos `;` seguidos son un corte; las versiones anteriores de la app lo leen sin fallar.
  * Notificación "Sin señal GPS desde las 18:22" a los 3 min sin GPS, con sonido una vez; se quita sola al volver (`AvisoSinGps`). No avisa si la señal se pierde ya parado.
  * Los minimapas de las rutas guardadas antes siguen uniendo los huecos: se quedan así (decidido por Jaime).
  * Una ruta sin GPS enseña un icono en el minimapa y ya no pone "© OpenStreetMap" sin mapa; "Quitar filtros" solo sale si hay alguno; la barra de pestañas se esconde con el teclado abierto.
  * Probado contra un servidor local en memoria con rutas inventadas (hueco, salto y sin GPS): en el navegador (oscuro), Rutas, detalle con su gráfica y mapa general; en el Xiaomi (oscuro), Rutas, detalle sin GPS, filtros y teclado. Pasan los tests. La notificación, en el Xiaomi apagando la ubicación en plena ruta: sale a los 3 min y se quita a los 9 s de volver a encenderla.

* **Rutas sin conexión** (27/12/2026, `commit 95`, PR #15 fusionado y desplegado, release `v1.7`): diseño en `docs/superpowers/specs/2026-12-27-rutas-sin-conexion-design.md`.
  * Sin internet, o si el servidor no contesta ("Subir más tarde" a los 10 s), la ruta se queda en el móvil con sus fotos (`AlmacenRutas`) y se puede empezar otra. Se sube sola al volver internet, aunque la app esté cerrada (`RutasPendientes`, WorkManager).
  * En Rutas, aviso "1 ruta sin subir" con "Subir"; al tocarlo se ven y se puede borrar alguna (`HojaPendientes`). La moto se elige también sin internet.
  * Al cerrar sesión se quedan en el móvil y se suben al volver a entrar con esa cuenta.
  * `ruta.clave_subida` (columna nueva, opcional, única por usuario): si se repite la subida, el servidor devuelve la misma ruta en vez de duplicarla.
  * Probado en el Xiaomi contra un servidor local en memoria: con la app cerrada, con dos fotos, con un servidor que no contesta, con dos motos, borrando una, cerrando sesión y volviendo a entrar; en claro, oscuro y letra al 130 %. Con la app firmada contra Render y Supabase, probado por Jaime el mismo día (ruta 73): llega una sola vez, con sus puntos y su moto; con dos fotos, probado el 29/12/2026 con la `v1.7` (ruta 79): sube sola en unos 13 s al volver el wifi, con la app en segundo plano; una ruta rechazada por el servidor solo está en los tests.

* **Aviso para quien no tiene moto** (27/12/2026, `commit 95`, PR #15): "¿Con qué moto la has hecho?" en el detalle de una ruta sin moto (con la ✕ no vuelve) y una sola notificación al día siguiente del registro, a las 18:00 (`AvisoMoto`). Iniciar ruta nunca pide nada (decidido por Jaime). Probado en el Xiaomi; la notificación, adelantando la hora.

* **Km por mes en el Panel de la web** (27/12/2026, `commit 95`, PR #15): barras de los 12 últimos meses (`KmMes`). Vista en el navegador en claro, oscuro y ancho de móvil.

* **Compartir la ruta** (28/12/2026, `commit 96`, PR #16 fusionado, release `v1.7`): en el ⋯ del detalle.
  * "Compartir imagen" (`ImagenRuta`): 1080 × 1350, siempre en oscuro, con nombre, fecha, trazada sin mapa, distancia, tiempo en marcha y máxima de cada lado.
  * Esa imagen, con fondo o **sin fondo** (la que sale elegida, al estilo de Strava, para ponerla encima de una foto propia): "Compartir imagen" abre una hoja con la vista previa, "Guardar en la galería" y "Compartir" (`HojaCompartir`; guardar, desde Android 10). Sin fondo y compartida directamente a Stories, Instagram le pone el fondo negro; guardada y añadida como pegatina de foto respeta la transparencia. Probado en el Xiaomi (claro, oscuro, letra al 130 % y en el editor de historias, sin publicar).
  * "Exportar GPX" (`ExportarGpx.kt`): posición, hora en UTC, velocidad e inclinación con su lado; se parte donde no hubo GPS. Avisa de que lleva el recorrido exacto hasta que se exporta una vez (se guarda en el móvil; decidido por Jaime, probado en el Xiaomi).
  * Los archivos van a la caché y se pasan con `FileProvider` (`CompartirRuta`); los de más de un día se borran al compartir otra vez.
  * Probado en el Xiaomi contra un servidor local en memoria: claro, oscuro, letra al 130 %, nombre largo, ruta con túnel que cruza la medianoche, sin GPS y sin conexión. Pasan los tests. Jaime ha probado a compartir la imagen y a abrir el GPX de una ruta real en gpx.studio (28/12/2026), y van bien; la altitud sale a 0 porque no se guarda.

* **Detalle, Datos, Moto, Guardar y Calibrar nuevos** (30/12/2026, rama `feature/detalle-y-datos`, `commit 100`, sin PR todavía): en la app y en la web; la base de datos no cambia. Maqueta: <https://claude.ai/artifact/8o4YFbuDtGZBCnb57uUfFR> (la de Guardar ruta es la antigua).
  * Dos motos inclinadas a los grados exactos de cada lado (`DibujoMoto`, `MotoInclinadaView`) en el detalle, Récords y Moto; la misma en Calibrar. Datos por temas, sin "Parado".
  * Mapa grande: al tocar un punto sale una ficha con su velocidad, inclinación y kilómetro, que busca un hueco para no tapar la ruta (`FichaMapa.kt`). Tocar una curva en el detalle lo abre en ella.
  * Quitados de la app la gráfica de la ruta (hasta que Jaime la eche en falta) y el mapa que encogía.
  * Guardar ruta: el nombre como título, y la moto, la descripción y las fotos en filas. El teclado ya no se queda abierto al salir. Con menos de 30 s, al finalizar se pregunta si se descarta.
  * Un punto por segundo al grabar (antes, cada 2). Cada punto usa la inclinación instantánea; el pico de 2 s del dispositivo solo cuenta para la máxima de la ruta. Unos 0,7 MB por hora de ruta en Supabase.
  * Gráfica de km desde el primer mes con rutas (con uno solo, por días). Márgenes iguales en las pestañas.
  * Probado en el Xiaomi con el móvil contra un servidor local en memoria: claro con letra al 130 % y oscuro. Pasan los tests (204). **Falta** probarlo con el ESP32 (grabar y Calibrar, que se ha visto sin conexión) y en moto.
  * **En la web:** el mismo diseño en el detalle, el Panel y la ficha de moto (`fragments/datos.html`), la moto nueva en la portada y los mismos nombres ("Inclinación", "Velocidad máxima"), también en el admin. En el mapa del detalle, la ficha sale al pasar el ratón por la ruta (con el dedo, tocando o arrastrando) y va a la vez que la gráfica, que se queda. Tarjeta Curvas nueva. Las cuentas de `recorrido.js` son las de la app: si cambian en una, cambiarlas en la otra.
  * Web probada en el navegador contra un servidor local en memoria: claro, oscuro, 1440, 1024 y ancho de móvil (el dedo, solo simulado). Pasan los tests del backend (128).
  * **Récords que llevan a su punto** (app y web): la velocidad máxima y la inclinación de cada lado abren la ruta con el mapa ya en ese punto. Con el dispositivo, la ficha puede marcar algo menos que el récord (el récord sale del pico de 2 s).
  * **Colores:** el azul vivo del modo oscuro, también en los botones del claro; tonos más vivos en la trazada del claro y el ángulo tras las motos, más visible en oscuro.
  * **Siluetas con brillo mientras carga** (`Esqueleto.kt`, `esqueleto.js`), solo si tarda más de 0,25 s: en las pestañas, la ficha de la moto, el mapa, las curvas y las fotos; en la web, además, al cambiar de página.
  * Probado con un servidor local lento, en el Xiaomi (oscuro, y claro con letra al 130 %) y en el navegador (claro, oscuro y ancho de móvil). Las siluetas de las fotos no se han visto (las rutas de prueba no tienen).
  * Corregido: la app se cerraba al tocar una curva si los puntos de la ruta tardaban en llegar. Ahora el detalle y el mapa grande comparten los puntos (`PuntosRuta`) y se descargan una sola vez: la curva se abre sin esperar. Probado en el Xiaomi con un servidor 3 s más lento, también matando la app con el mapa abierto. Pasan los tests (207 de la app, 128 del backend).
  * El servidor local con `arrancar-servidor.bat` usa la base de datos de Supabase: cada consulta tarda unos 40-80 ms en ir y volver, y cada pantalla hace varias.

* **Curvas de cada ruta** (28/12/2026, `commit 97`, PR #17 fusionado, release `v1.7`): tarjeta en el detalle con cuántas hay a cada lado y la más inclinada. "Ver las 22 curvas" abre la lista, con la velocidad y el kilómetro de cada una (desde el 30/12/2026, siempre de la más inclinada a la menos); al tocar una, sale ampliada en la gráfica y marcada en el mapa.
  * Una curva empieza al llegar a 15° y no acaba hasta bajar de 8°, cambiar de lado o perder el GPS (`Curvas.kt`). Se calcula en el móvil con los puntos de la ruta; el servidor no cambia. Las rutas sin lado guardado (49 y 50) no enseñan la tarjeta.
  * Comprobado con la ruta 72 contra el rumbo del GPS: de 22 curvas, las 22 aciertan el lado, pero en 3 el GPS apenas ve giro (las dos de más de 100 km/h y una corta al final). Depende de lo bien que mida la inclinación: con el dispositivo puede contar de más.
  * Probado en el Xiaomi con rutas reales (72 y 70): oscuro, claro y letra al 130 %. Pasan los tests. Una ruta sin ninguna curva dice "En ninguna te has inclinado 15° o más."; visto en el Xiaomi (oscuro) el 29/12/2026.

* **Vincular y Recortar foto con el aspecto nuevo** (27/12/2026, `commit 95`, PR #15): revisadas en el Xiaomi, Vincular con el ESP32 delante. Recortar foto estaba bien; en Vincular, el dispositivo va ahora en tarjeta y el campo del PIN lleva la letra de la app.

* **Trazada del login** (24/12/2026, `commit 86`, release `v1.7`): más gruesa, con curvas más marcadas y los colores en degradado (`TrazadaView.pintarDeAdorno`). Vista en el Xiaomi en claro, oscuro y con letra al 130 %.

* **Identidad visual y repo:**
  * Logo nuevo: icono de la app (con versión monocromo), logo del login, favicon y logo de la web, `logo.svg` y `README.md` del repositorio.
  * `CLAUDE.md`, este traspaso y skills en `.claude/skills/` (`diseno-trackify`: aspecto y distribución de la app; `diseno-web-trackify`: lo mismo para la web, creada el 21/12/2026).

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
* **Entrar directamente al verificar (13/12/2026, en el `commit 29`):**
  * Web: al pulsar el enlace (`/verificar`) se abre la sesión y se va a `/bienvenida` (o `/panel` si ya la hizo), sin pasar por el login.
  * App (Android App Links): el enlace `https://trackify-sc4j.onrender.com/verificar?token=` se abre en `VerificarEnlaceActivity`, que llama a `POST /api/auth/verificar`, guarda la sesión y lleva al onboarding. Si Android no reconoce la app, el enlace abre la web y también se entra.
  * Android solo abre la app si la huella SHA-256 de la firma de la APK está en `/.well-known/assetlinks.json` (`AssetLinksController`, en `application.properties`; no son secretas). Hay una propiedad con nombre por clave, que `app.android.huellas` une (las vacías se ignoran): `app.android.huella.release` (`trackify-upload.jks`, APK de GitHub Releases y clave de subida de Play; guardada con su contraseña en la carpeta `firma/` del repo, ignorada en `.gitignore`: nunca se sube a GitHub y su copia de seguridad es OneDrive), `app.android.huella.debug` (`debug.keystore` del sobremesa; el del portátil tiene otra huella y con esa la app instalada desde Android Studio abre la web) y `app.android.huella.playstore` (Play App Signing, sacada de Play Console → Firma de aplicaciones).
  * El inicio de sesión con Google en el móvil también depende de la firma: en Google Cloud (proyecto "El tumbometro" → Credenciales) hay un cliente OAuth Android por huella SHA-1: "Trackify debug sobremesa", "Trackify debug portatil" (SHA-1 `75:C0:E8:05:…:EB:8E`, añadido el 16/12/2026), "Trackify Android (clave de subida - APK GitHub)" y "Trackify Android (firma Play)". Sin el de la clave que firma la APK, Google vuelve al login sin dar error.
* **Correos por la API de Brevo (13/12/2026, en el `commit 28`):** Render en plan gratuito bloquea los puertos SMTP (25, 465, 587), así que con `BREVO_API_KEY` `CorreoService` envía por HTTPS a Brevo; sin ella sigue por Gmail SMTP (en local). Afecta a la verificación y a recuperar la contraseña.
* **Cambiar la contraseña cierra las sesiones (14/12/2026, en el `commit 31`):** `Usuario.versionSesion` sube en `cambiarContrasenia` (recuperar contraseña) y al verificar con Google una cuenta sin verificar. Va como dato `ver` en el JWT (los tokens antiguos cuentan como 0): si no coincide, `JWTAuthenticationFilter` deja la petición sin autenticar (401) y la app vuelve al login. En la web, `CuentaBloqueadaFilter` guarda la versión en la sesión y la cierra con `/login?contraseniaCambiada`. Test: `CambioContraseniaSesionTest`. Probado el 14/12/2026 en el móvil contra Render: al restablecer la contraseña, la app vuelve al login en la siguiente petición al servidor (Perfil no la hace, Rutas sí).
* **Aviso del límite de enlaces (14/12/2026, en el `commit 31`):** recuperar contraseña y reenviar la verificación (web y app) siempre dicen lo mismo exista o no la cuenta, y ahora explican que hay un máximo de 3 enlaces por hora (si se pasa, el servidor no envía nada pero el aviso no cambia, para no revelar qué correos están registrados).
* **Permisos BLE (14/12/2026, en el `commit 31`):** la ubicación solo se pide en Android 11 o inferior (`maxSdkVersion="30"` en el manifest; en 12+ basta `BLUETOOTH_SCAN` con `neverForLocation`). En Android 11 o inferior, si la ubicación del sistema está apagada, Telemetría y Vincular dispositivo avisan con botón para activarla (`ConexionBle.faltaUbicacionActiva`), porque si no el escaneo no encuentra nada. Desde el modo móvil la ubicación ("mientras se usa la app") se pide en todas las versiones al grabar con el móvil. Si no hay ningún Trackify vinculado, "Conectar dispositivo" ya no pide permisos ni Bluetooth: avisa directamente con un botón "Vincular" que abre Mis motos.

* **Modo móvil de captura (16/12/2026, commits 33–45, fusionado en `master` con el PR #1):** se graba también solo con el móvil, sin el ESP32. Diseño en `docs/superpowers/specs/2026-12-16-modo-movil-design.md`.
  * Dos fuentes con la misma interfaz `FuenteTelemetria`: `ConexionBle` (ESP32) y `SensoresMovil` (GPS 1/s + giróscopo y acelerómetro ~50/s). `Telemetria` lleva el signo (derecha positiva, izquierda negativa, igual que el firmware); los puntos y la máxima se guardan sin signo.
  * Tumbada con el móvil sin calibrar: `asin(velocidad × giro alrededor de la gravedad aparente / g)` (`CalculoTumbada`), 0 por debajo de 10 km/h, con el error del giróscopo corregido al estar parado. Da igual dónde vaya el móvil (manillar, bolsillo o chaqueta).
  * Se elige con el selector Móvil / Dispositivo (ver abajo). La moto es obligatoria: sin motos se pide añadirla, y con varias hay campo Moto al guardar (la última usada con el móvil ya elegida).
  * Medidor de aguja en Telemetría (`MedidorInclinacion`, colores de `ColorTumbada` como en la web). Grabando con el móvil por debajo de 10 km/h sale el aviso "La inclinación se mide a partir de 10 km/h" (sin aviso, parecía que no funcionaba); su hueco se reserva mientras dura la ruta con el móvil (también sin GPS), para que la tarjeta no cambie de alto. El número de la inclinación sigue a la aguja suavizada (`MedidorInclinacion.alMoverse`), no al dato en bruto, y va en grados enteros con histéresis de 0,75° (`Formato.gradosEnDirecto`) para que se lea sin parpadeo (a 20 datos/s en bruto y con decimal era ilegible); el historial, los récords y el detalle siguen con decimal. La velocidad se refresca como mucho cada 40 ms. Probado el 17/12/2026 en el Xiaomi por ADB contra el servidor del sobremesa (parado, con GPS de pruebas): número en grados enteros, aviso a 0 km/h, hueco reservado sin GPS y grabar con el ESP32 recién flasheado. Falta verlo por encima de 10 km/h (el GPS de pruebas de ADB no deja fijar velocidad): en moto.
  * Servicio en primer plano de tipo `location` con el móvil (`connectedDevice` con el ESP32) y wake lock para que no se duerma; solo ubicación "mientras se usa la app". Si Android para la grabación en segundo plano, avisa con una notificación para volver a abrir la app.
  * Backend y web: `Ruta.origen` (`DISPOSITIVO`/`MOVIL`) e `inclinacionMaxIzquierda`/`Derecha`, obligatorios (400 si faltan); récords por lado en las estadísticas y por moto; icono de origen en el historial (web y app) y "Izq. · Der." en el detalle, el perfil y cada moto. Las rutas antiguas (todas de prueba) se borraron de Supabase al añadir las columnas.
  * Probado en el Xiaomi contra el servidor local: grabar, guardar, historial, detalle, perfil, matar la app y recuperar la ruta, descartar. Falta la prueba en moto.
  * **Release `v1.2`** (16/12/2026, `commit 46`, versionCode 2): APK firmada con `trackify-upload.jks` y publicada en GitHub Releases; `/descargar` apunta siempre a la última release. La `v1.1` ya no puede guardar rutas (no manda `origen`): quien la tenga debe actualizar. Para firmar: `assembleRelease`, `zipalign` y `apksigner sign --ks firma/trackify-upload.jks` (la contraseña la escribe Jaime).
  * **Release `v1.3`** (17/12/2026, `commit 49`, versionCode 3): los arreglos menores de abajo, firmada con `trackify-upload.jks` (misma clave que la `v1.2`, así que se actualiza encima sin desinstalar) y publicada en GitHub Releases.
  * **Release `v1.4`** (18/12/2026, `commit 54`, versionCode 4): modo claro, Ajustes y las mejoras del medidor del `commit 50`, misma firma; `/descargar` ya la da. No lleva el giróscopo del ESP32 (va en la `v1.5`).
  * **Release `v1.5`** (23/12/2026, versionCode 5): todo lo fusionado desde la `v1.4` hasta el PR #3; sin la pestañita.
  * **Release `v1.6`** (23/12/2026, versionCode 6): la pestañita, el pop up de conexión, el icono de Bluetooth y el logo con fondo negro; `/descargar` ya la da.
  * **Release `v1.7`** (versionCode 7, `commit 99`): todo desde el `commit 84`. Publicada el 29/12/2026 e instalada en el Xiaomi; `/descargar` ya la da.
  * **Arreglos menores tras la revisión** (16/12/2026, `commit 48`, PR #2, en la `v1.3`): sin posición del GPS durante 5 s (túnel) vuelve a "Esperando señal GPS…" y la notificación lo refleja; con solo ubicación aproximada pide la "ubicación precisa"; al finalizar sin red, si hay varias motos (o ninguna en caché) no se guarda a ciegas: diálogo "Sin conexión" con Reintentar / Seguir grabando / Descartar; en una instalación nueva sin red, antes de grabar intenta bajar las motos y, si no puede, pregunta si grabar con el móvil; el número de la inclinación se refrescaba como mucho cada 150 ms (ahora 40 ms, ver abajo; la aguja con todos los datos); `GrabacionService` se quita siempre de `SensoresMovil`; el backend rechaza tumbadas negativas (`@PositiveOrZero`, 400). Probado el 17/12/2026 en el Xiaomi por ADB contra el servidor del portátil (el túnel con un proveedor GPS de pruebas): todo bien. Una vez, al pulsar Reintentar en "Sin conexión" justo al volver el wifi, no apareció ningún diálogo y la ruta quedó pausada (Finalizar la recupera); no se ha podido repetir.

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
9. Distribución: APK firmada en GitHub Releases con botón y QR en la landing y página `/privacidad` (Play Store se descartó el 11/12/2026 y se recupera el 14/12/2026 junto con el modo móvil).

### Pendientes

* **Pruebas que quedan** (lista del recordatorio del 24/12/2026, sin lo ya probado):
  * En casa: hecho todo el 24/12/2026 (desenchufar el ESP32 en ruta, que la búsqueda de ubicación empiece la ruta sola y guardar con dos fotos).
  * **En moto:** hecho lo principal el 28/12/2026 (dispositivo calibrado en la moto, sin cortes; ver "Salida a Berrocal del 28/12/2026"). Queda el mismo tramo con curvas con el dispositivo y con el móvil: ese día fueron carreteras distintas. La pantalla apagada, probada: Jaime la lleva siempre así y no hubo cortes.
  * Antes de salir: Trackify en "Sin restricciones" y el módulo GPS con la antena hacia arriba y viendo cielo, no en el fondo del baúl (sin GPS el ESP32 no calcula la inclinación). El 24/12/2026 cogió señal dentro de casa en unos 2 minutos, así que el módulo parece ir bien.
  * Después: Jaime avisa a Claude cuando estén guardadas y se miran en Supabase los ángulos, los cortes y la parada.
  * Para la moto, la `v1.7`, ya instalada en el Xiaomi. Falta ver en moto el arreglo de los 46,8°.
  * Leerse al sol: comprobado, se lee bien.
* **Rediseño de la app, lo que queda:** nada pendiente de revisar en el móvil, salvo el paso 2 de Calibrar bien hecho (ver Hechas).
* **Rediseño de la web:** hecho y fusionado en `master` (22/12/2026, `commit 73`, PR #12; diseño en `docs/superpowers/specs/2026-12-22-rediseno-web-design.md`, guías en la skill `diseno-web-trackify`).

* **Modo móvil de captura: lo que queda** (está hecho, ver la sección de Hechas):
  * Probarlo **en moto con los dos modos a la vez**, con el móvil en el manillar y en el bolsillo, y ajustar con lo que salga el filtro del giróscopo (`ALFA_GIRO`), el del acelerómetro y `VELOCIDAD_MIN_MS` (2,8 m/s). Comprobar también que con la pantalla apagada no se pierden datos.
  * **Giróscopo en el firmware:** hecho (ver Hechas, firmware); falta ajustar sus filtros en moto igual que los del móvil.
  * Play Store: declarar en Play Console el servicio en primer plano de ubicación (puede pedir vídeo).
  * Los arreglos menores que dejó la revisión están hechos y publicados en la `v1.3` (ver Hechas). El `motoId` de otra cuenta se sigue ignorando (la ruta queda sin moto) en vez de dar 400, a propósito: con un 400 la `v1.2` reintentaría para siempre y se perdería la ruta.
* **Ideas de la app** (decidido por Jaime el 28/12/2026):
  1. **Comparar dos rutas del mismo tramo** (aplazada, por si acaso): para el capítulo de resultados se puede sacar de la base de datos sin hacer una pantalla.
  2. **Mantenimiento por moto** (idea futura, hay que darle una vuelta antes de implementarla): barra de progreso por pieza ("Ruedas, 1.000 de 6.000 km") y fecha aproximada del cambio según el ritmo. Lo que falta por resolver: solo cuentan los km grabados, y pedir al usuario que apunte los de la moto y los cambios ya hechos es demasiado pesado (la opción de apuntar el cuentakilómetros y corregirlo de vez en cuando no convence a Jaime).
  3. **Repasar los mensajes de la app** (30/12/2026): a Jaime algunos le suenan raros por cómo están escritos. Verlos todos juntos y reescribirlos más naturales.
  4. **Rediseño del detalle, Datos, Moto, Guardar y Calibrar:** hecho, en su rama (ver Hechas).
     * Rutas con inclinación falsa: borradas la 52, la 53 (con sus 2 fotos), la 68 y la 69 (30/12/2026). Copia de las cuatro (puntos y fotos), para la memoria, en `OneDrive/Trackify-copias/rutas-borradas-2026-12-30`, fuera del repo.
* **Acceso a producción en Play Console:** identidad verificada (10/12/2026) y la app `com.jaimeaq.trackify` ("Trackify: rutas en moto") en **prueba cerrada**. Falta la prueba cerrada con al menos 12 testers durante 14 días seguidos para pedir producción; ya se puede empezar (el modo móvil está publicado); antes hay que subir el `versionCode 4` a Play y declarar el servicio de ubicación. **Decidido el 27/12/2026: Play Store se deja para después del TFG**, con la app más avanzada.
* **Pruebas reales en moto** del flujo completo con los dos modos (grabación en segundo plano, reconexión BLE, subida a Render), con la `v1.7`.
* **Hardware y montaje final:** caja estanca en la moto alimentada desde la batería (12V–14.5V) con fusible de 2A y convertidor Buck DC-DC a 5.0V (preferiblemente bajo llave de contacto).
* **Memoria del TFG:** redacción del documento (avance **por confirmar**).
* **Problemas de la primera salida en moto con el ESP32** (21/12/2026, firmware de la rama `feature/giroscopio-esp32`, PR #3 fusionado el 23/12/2026; rutas 51–53 de la cuenta de Jaime en Supabase). Ver los datos con `select` sobre `ruta` y `datos` (solo lectura):
  * **Inclinación de 90°:** en "Subida a Berrocal" el error crece con la velocidad (mediana 29° entre 60 y 80 km/h, unos 50° por encima de 100, tramos clavados en 90° a ambos lados), cuando el rumbo del GPS da unos 7°. Equivale a unos 15 °/s de giro que no existe; **la causa sigue sin saberse** (los puntos guardan el pico de 2 s sin signo, que no basta para distinguir ruido de desviación). Puesto el control con el GPS y el tope (ver Hechas): tapa el síntoma, no la causa. Flasheado; falta probarlo en moto y, de paso, registrar el giro en crudo con `GIRO` (hace falta un portátil conectado por USB). No fusionar el PR #3 hasta verlo en moto.
  * **GPS congelado:** en la ruta 52, de 16:58 a 17:02 la velocidad se quedó fija en 47 km/h con 0°: el firmware deja de calcular la tumbada cuando el GPS caduca (5 s), pero `enviarTelemetria()` seguía mandando la última velocidad y posición. Arreglado (22/12/2026): pasados 5 s sin dato manda 0; flasheado, sin probar con señal.
  * **Línea recta en el mapa:** `MapaRutaHelper.puntosValidos` quita los puntos 0,0 y `pintarTrazada` une los que quedan, así que une el último punto antes del corte con el primero después. Además hay saltos de posición imposibles del GPS (1,1 km en 2–3 s) y un hueco de 76 s sin ningún punto (17:04:25–17:05:41, la app dejó de recibir datos). Arreglo previsto: cortar la línea cuando haya un hueco de tiempo o un salto imposible, y no contar esos tramos en la distancia (`MapaRutaHelper.kt`, `GrabacionRuta.kt`, y `Trazada.java` si los minimapas lo necesitan). En la app ya lo arregla el PR #11.
  * **Ruta con "3 minutos" de media hora:** la ruta 53 duró 71 min, pero el GPS solo tuvo fix 2 minutos (18:20:33–18:22:33). Sin GPS la app cree que estás parado y, pasados 10 min, entra en pausa (un punto por minuto); por eso solo cuenta 233 s en marcha (el total, 4257 s, sí está guardado). La app no paró nada: era el GPS sin fix. Ahora la app avisa a los 3 min sin GPS (ver "Huecos sin GPS y aviso" en Hechas).
  * **Trazada fuera de la carretera** (24/12/2026): en la ruta 52 la línea del dispositivo se separa de la 50 (misma carretera, con el móvil) 6-7 m al principio y luego 40-130 m, máximo 233. Parece mala señal, sin confirmar. El GPS tiene que ser el del dispositivo, no el del móvil (decidido: si no, el hardware pierde el sentido), y va dentro de la moto.
    * Cada punto guarda ahora los satélites y la precisión (`datos.satelites` y `datos.hdop`; HDOP 1 es muy buena, más de 5 mala), solo para mirarlos en Supabase. Hecho en firmware, app y servidor (`commit 87`), con tests y compilado; desplegado en Render y flasheado (24/12/2026; en mesa manda las tramas de 7 campos, sin señal GPS: 0 satélites y HDOP 25,5). App nueva instalada en el Xiaomi (`firma/trackify-1.6-gps-firmada.apk`, sin publicar) y los datos llegan a Supabase.
    * **Prueba parado, 3 min cada una** (24/12/2026): dentro de casa (ruta 66), 4-6 satélites casi todo el rato, velocidades falsas de hasta 15,3 km/h, la posición se va hasta 54 m, 0,2 km que no existen y una inclinación falsa de 5,6° (sale de la velocidad del GPS). En el patio, entre paredes (ruta 67), de 6 a 12 satélites, 0 km/h casi siempre y como mucho 13 m. El HDOP marca 2 en los dos sitios, así que para el filtro sirve más el número de satélites; con 6 los hay buenos y malos, el límite se decide con la ruta en moto.
    * Después, una salida con el módulo en su sitio definitivo (bajo plástico, antena hacia arriba) por una carretera ya grabada con el móvil. Pocos satélites: antena activa externa o cambiar de sitio. Muchos y aun así desviado: otro módulo (p. ej. u-blox M10). Con esos datos se elige el límite de un filtro que descarte posiciones malas.
  * **Salida al polígono** (24/12/2026, rutas 68 con el dispositivo y 69 con el móvil, hasta 135 km/h; casi el mismo camino en sentidos contrarios):
    * **GPS del dispositivo, bien:** en marcha casi siempre 11-12 satélites y HDOP 0,9-1. En la autovía queda a unos 20 m de la línea del móvil, lo que cuadra con ir por el otro sentido. No hace falta cambiar módulo ni antena.
    * **Cortes:** cinco huecos de 9-11 s entre las 17:07:59 y las 17:11:14, tres con vuelta a 0 satélites y HDOP 25,5 (lo mismo que recién encendido), y a las 17:11:52 se reinició solo el GPS. Se pierden a la vez Bluetooth y GPS: lo más probable es que falle la corriente un instante (iba con powerbank: cable o conector). Solo perder el GPS no lo explica: a las 17:06:16 lo perdió 20 s y siguieron llegando puntos cada 2 s. Falta confirmarlo guardando el motivo del reinicio (`esp_reset_reason`).
    * **Inclinación del dispositivo:** en recta marca unos 17° (el GPS da 1-3°) y casi siempre a la derecha: está pegada al margen de 15° del control. Causa probable: al reiniciarse en marcha, `medirSesgoArranque()` mide el error del giróscopo con la moto moviéndose y lo deja mal.
    * **Inclinación del móvil:** también mal, 12-15° en recta y siete puntos de 90° en recta a más de 110 km/h. Sin desviación clara a un lado hasta 80 km/h: es ruido, el filtro del giro (`ALFA_GIRO` 0,15) es muy flojo, la fórmula lo multiplica por la velocidad y se guarda el pico de cada 2 s. Afecta igual al firmware.
    * Moviendo el cable y dando golpes en casa no se corta. Tras la próxima salida, leer `REINICIOS`: si no hay arranques a la hora de los cortes, es solo el Bluetooth; si los hay, el motivo dice si es corriente o el programa.
    * Arreglo de la inclinación hecho en firmware y app (ver "Cálculo nuevo de la inclinación" en Hechas). **Falta** calibrar el ESP32 ya fijo en la moto, instalar la app firmada y otra salida para ajustarlo.
    * En las curvas los dos aciertan el lado (33 de 37 y 21 de 22), con unos 8° de diferencia con el GPS.
    * La parada de más de 2 min con el móvil funcionó: pausa y siguió sola. Sin huecos en marcha con el móvil. Con el dispositivo no hubo parada larga, pero se da por buena (decidido por Jaime): la pausa es la misma para los dos y ya se probó en casa.
  * **Prueba en coche con el cálculo nuevo** (24/12/2026, ruta 70, dispositivo, 20 min y 25 km, hasta 117 km/h): ningún corte y siempre 9 satélites o más. En recta marca 1-2° de mediana (máx. 8,4° por encima de 90 km/h; antes, unos 17° en la moto), sin desviarse a un lado, y acierta el lado en 73 de 78 curvas. No sustituye a la moto: el coche no se tumba y vibra menos. `REINICIOS`: ningún arranque durante el viaje.
  * **Salida en moto del 26/12/2026** (rutas 71 con el dispositivo y 72 con el móvil):
    * **Los cortes son de corriente, confirmado con `REINICIOS`:** la ruta 71 va bien 3 min casi parado y, en marcha, tiene 14 huecos en 5 min. De los 19 arranques anteriores guardados (12:55-12:59 UTC), 17 son "se quedo sin corriente" y 2 "BAJON DE TENSION"; ninguno del programa. En el coche no pasó ni una vez, así que apunta a un cable o conector que se mueve con la vibración; falta saber cuál. Hasta arreglarlo no vale la pena probar la inclinación del dispositivo.
    * **Móvil con el cálculo nuevo, mucho mejor:** sin huecos, acierta el lado en 36 de 37 puntos con curva clara (10° o más según el GPS) y ya no salen los 90° en recta. A más de 100 km/h, en recta, marca sobre todo 3-7°, con algún pico de 11°. El récord de esa ruta (29,7° a la izquierda, a 12-18 km/h) sale de un **cambio de sentido real**: el rumbo del GPS gira unos 180° en 6 s. La media de esos segundos da unos 15°, así que el pico puede estar algo alto (o ser el giro del cuerpo, si el móvil iba encima), pero no se puede saber sin otra referencia y no se toca el cálculo. Por debajo de 20 km/h el límite del GPS no actúa.
  * **Salida a Berrocal del 28/12/2026** (74 con el móvil, ida; 75 con el dispositivo sin calibrar, subida; 76, corta, y 77, vuelta, con el dispositivo ya calibrado según Jaime). Placa soldada, alimentada desde el USB de la moto y pegada al chasis de forma provisional:
    * **Sin cortes:** ningún hueco en marcha en unos 40 min y 40 km, hasta 125 km/h. El GPS, de 8 a 16 satélites (casi siempre 13-15) y HDOP de 1,2 como mucho. Los cortes del 26/12 eran del montaje anterior (protoboard, cable o powerbank).
    * **Inclinación creíble:** máximas de 42,3° y 49,3° sin calibrar, y de 35,3° (izq.) y 41,4° (der.) calibrado. Comparando punto a punto con el rumbo del GPS en curvas de 10-20°, la correlación pasa de 0,77 sin calibrar a 0,96 calibrado, y el lado coincide en 145 de 146 puntos (150 de 166 sin calibrar). Es la misma carretera en sentido contrario.
    * Calibrado marca de mediana 4° (izq.) y 9° (der.) más que el GPS en el pico de cada curva. Parte es normal: el GPS promedia unos 4 s y se come los picos. La derecha sale unos 4-5° más alta que la izquierda también sin calibrar; causa sin saber. Sin otra referencia no se puede dar el error real.
    * **Móvil (ruta 74):** en curva bien (lado correcto en 67 de 70 puntos), pero su máxima de **46,8° es falsa**: 6 s a 111 km/h en plena recta (16:57:36), igual a los dos lados. Es el tope del cálculo (lo que vio el GPS, 31,8°, más 15°), así que en ese momento un solo dato del GPS abrió el límite mientras el giróscopo marcaba mucho giro (probablemente el móvil moviéndose).
      * **Arreglado en la app** (28/12/2026, `commit 99`): el giro del GPS se sacaba con la hora de llegada de cada dato; si el móvil se atasca y llegan dos casi juntos, 1° de ruido parece un curvón. Ahora usa la hora de la medida (`medidoMs`). Con una ruta simulada baja de 49° a menos de 20° y las curvas quedan idénticas. Es la causa que mejor encaja, sin confirmar: la ruta no guarda la hora de llegada. Si fuera un rumbo malo de verdad, seguiría pasando; filtrar rumbos sueltos se probó y se descartó, porque recorta las curvas cortas (una de 35° pasaba de marcar 30° a 17°). Falta verlo en moto.
      * **Firmware, pendiente y sin prisa:** `actualizarTumbadaGps()` también usa la hora de llegada (`millis()`). En la salida no se ha visto el fallo. Recordatorio programado para el miércoles 30/12/2026 a las 11:00.
  * **GPS sin señal:** el módulo iba en el cajón trasero, pegado con cinta de doble cara al suelo, con el LED sin parpadear (sin fix), y ni sacado del baúl cogió señal al momento. El powerbank queda descartado (durante los 53 min sin GPS el ESP32 siguió conectado y mandando datos). Causa probable: poco cielo para la antena o un arranque en frío largo; pendiente de probar el módulo en una ventana, con la antena hacia arriba, mirando en el Monitor Serie los satélites (`Sats:`) y cuánto tarda en fijar; si fuera coge pronto y en el baúl no, es el sitio de montaje; si ni fuera coge, revisar módulo y cableado.
  * **App cortada en segundo plano (causa muy probable: ahorro de batería):** en las rutas 55 y 56 (22/12/2026, con el móvil y con GPS) dejan de llegar puntos de golpe durante 17 y 10 min, ni siquiera el de cada minuto de las paradas: Android había parado o congelado la app. Como ese hueco sin datos se descuenta como parada, quedan "3 minutos" en marcha. El Xiaomi tenía la app en "Ahorro de batería (recomendado)". Se repite quieto en casa con el ahorro puesto (ruta 59, 23/12/2026): un punto por minuto hasta las 22:03:46 y nada hasta las 23:08:22; sin moverse no se nota, porque la app ya estaba "en pausa". Con "Sin restricciones" (ruta 60, "Prueba 2", 23/12/2026) no hay huecos, pero no demuestra nada: duró 8 min y la 59 también fue bien los primeros 8.
    * **Ruta 61 ("Prueba 3", 24/12/2026, 36 min):** no vale como prueba. Va sin huecos 18 min, hasta las 00:01:07, y a las 00:01:54 el móvil cerró la app con `OneKeyClean`: es el botón de limpiar todo de recientes, que en el Xiaomi cierra la app aunque esté grabando y sin avisar. En la 59 es otra cosa: la app no se cerró, seguía abierta pero sin recibir datos. El motivo de cada cierre se ve por USB con `adb shell dumpsys activity exit-info com.jaimeaq.trackify`.
    * **Ruta 62 ("Prueba siguiente", 24/12/2026, 33 min, "Sin restricciones"):** sin ningún hueco, pero el móvil estuvo enchufado al portátil por USB todo el rato y cargando Android ahorra mucho menos, así que no cierra la duda. Lo mejor desenchufado sigue siendo la 61 (18 min bien).
    * **Ruta 63 (24/12/2026, 24 min 34 s, "Sin restricciones" y desenchufado):** sin ningún hueco (la 59, con el ahorro puesto, se cortó a los 8 min). Se da por buena la causa: **era el ahorro de batería**. Falta confirmarlo en una salida larga en moto.
    * **Avisos al usuario:** hechos (ver "Que la ruta no se corte" en Hechas). Los huecos se comprueban en Supabase con la diferencia de `hora` entre puntos seguidos de `datos`: con el móvil, 2 s en marcha y 1 min en pausa; más que eso es un corte.
    * No explica que el GPS del ESP32 no coja señal.


### Descartadas (fuera del alcance del TFG)

* **Red social y comunidad:** rutas públicas, feeds, seguidores o rankings.
* **Web como interfaz principal:** la interfaz principal sigue siendo el móvil; la web es un complemento para consultar las rutas desde el ordenador (aunque ya está completa).
* **Modificación del Anexo II y trabajo desde la red de la UHU.**

---

## 4. Tecnologías, arquitectura y base de datos

| Capa | Tecnologías y herramientas | Motivo de la decisión |
| --- | --- | --- |
| **Hardware embarcado** | **ESP32 (D0WD-V3)**, **MPU6050/6500** (I2C, pines 21/22, `0x68`), **GPS ATGM336H/NEO** (UART2, pines 16/17, 9600 bps), **Buck DC-DC 12V→5V + fusible 2A**, Arduino IDE (C++). | BLE nativo, doble núcleo y Flash (`Preferences`) a bajo coste. Sin SIM: delega Internet en el móvil. La calibración 3D permite montar el sensor en cualquier ángulo. |
| **Comunicación BLE** | **BLE GATT / UART** (`SERVICE_UUID: 6E400001-B5A3-F393-E0A9-E50E24DCCA9E`), trama CSV de 7 campos cada 50 ms. | Telemetría continua con bajo consumo y sin depender de cobertura móvil. |
| **App Móvil** | **Kotlin**, Android Studio, **Material Design 3**, **Retrofit + Gson**, `BluetoothGatt`, **MapLibre** (mapas de OpenFreeMap, sin clave), **Coil** (imágenes), **Credential Manager** (Google), servicio en primer plano. | Control directo de BLE y permisos de Android 12+; despliegue en el móvil de pruebas (Xiaomi). |
| **Backend** | **Java 21**, **Spring Boot 4.0.0**, Spring Web, Spring Security (OAuth2 + JWT), Spring Data JPA (Hibernate 7.1.8), Lombok, Validation, Maven, IntelliJ IDEA. Tests con **H2**. | API REST JSON para Android y web Thymeleaf en el mismo proyecto; el móvil nunca conecta directo a la BD. |
| **Web** | **Thymeleaf**, CSS y JS propios (`trackify.css`, `trackify.js`), **Leaflet** con fondo **MapLibre GL** y OpenFreeMap (mapas), gráficas en `ruta.js`. | Consultar rutas desde el ordenador reutilizando los mismos datos. |
| **Despliegue** | **Render** (plan gratuito, Docker) en `https://trackify-sc4j.onrender.com/`. | Backend accesible desde cualquier red sin depender de la IP del PC. |
| **Base de Datos** | **PostgreSQL 17.6** en **Supabase** (región `aws-1-eu-west-3`), Transaction Pooler (puerto `6543`). | BD relacional gestionada sin coste y compatible con la generación de tablas de Hibernate (`ddl-auto=update`). |

### Estructura de la Base de Datos (Entidades JPA)

* **`usuarios` (`Usuario`):** `id`, `nombre`, `email` (único), `contrasenia` (BCrypt), `biografia`, `fotoURL`, `pais`, `onboardingCompletado`, `rol`; relaciones con `Ruta` y `Moto`.
* **`ruta` (`Ruta`):** `id`, `nombre`, `fecha`, `horaInicio`, `horaFin`, `descripcion`, `distanciaKm`, `duracionSegundos` (en marcha), `duracionTotalSegundos` (con paradas, opcional), `velocidadMaxima`, `inclinacionMaxima`, `@ManyToOne` con `Usuario` y `@OneToMany(cascade = ALL)` con los puntos (con `@JsonIgnore` en el listado).
* **`datos` (`Datos`):** `id`, `latitud`, `longitud`, `velocidad`, `inclinacion`, `hora` (`LocalTime`), `satelites` y `hdop` (opcionales, no se mandan a la app ni a la web), `@ManyToOne` con `Ruta`.
* **`moto` (`Moto`):** `id`, `marca`, `modelo`, `apodo`, `anio`, `cilindrada`, `color`, `potencia`, `fotoURL`, `@ManyToOne` con `Usuario`, `@OneToOne` con `Dispositivo`.
* **`dispositivo` (`Dispositivo`):** `id`, `serie` (única, 6 hex), `pinHash` (BCrypt), `notas`, `fechaAlta`, `fechaVinculacion`, `usuario` y `moto` (nulos si está libre).
* **`foto_ruta` (`FotoRuta`):** `id`, `url`, `miniUrl` (opcional), `fecha`, `@ManyToOne` con `Ruta` (máx. 5 por ruta).
* **`token_recuperacion` (`TokenRecuperacion`) y `token_verificacion` (`TokenVerificacion`):** `tokenHash`, `caduca`, `usado`, `usuario`.
* `usuarios` suma `bloqueado`, `verificado` (por defecto `true`) y `fechaRegistro`; `ruta` suma `moto` (opcional) y sus fotos.

---

## 5. Estado actual del código

* **Repositorio (`Trackify`):** en `C:\Users\Jaime\OneDrive\Trackify`, subido a `github.com/Jaimeaq11/Trackify`. Carpetas: `TrackifyBackend`, `AndroidStudio`, `ArduinoIDE`, más `README.md`, `logo.svg`, `CLAUDE.md` y este traspaso.
  * **Ramas y PRs (desde el 15/12/2026):** `master` es lo que despliega Render y los cambios pequeños van directos a ella; las funcionalidades grandes van en una rama `feature/...` o `fix/...` y entran en `master` con un PR fusionado con *merge commit* (reglas en `CLAUDE.md`). La primera fue `feature/modo-movil` (PR #1, fusionado el 16/12/2026). Lo anterior se hizo directamente en `master` y se deja así.
  * **Integración continua:** GitHub Actions (`.github/workflows/tests-backend.yml`) ejecuta los tests del backend (H2, sin secretos) en cada PR a `master` y en cada push a `master`.

* **Backend:**
  * Desplegado en Render (`https://trackify-sc4j.onrender.com/`) y también arranca en local en el `8080` (`arrancar-servidor.bat` o Run Configuration de IntelliJ).
  * Variables de entorno: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CLIENT_ID`, `CLIENT_SECRET`, `REMEMBER_ME_KEY`, `SUPABASE_URL`, `SUPABASE_KEY` (clave service_role / secret), `MAIL_USERNAME` (remitente, verificado como *sender* en Brevo), `MAIL_PASSWORD` (contraseña de aplicación de Gmail, solo para SMTP en local), `BREVO_API_KEY` (envío en Render), `APP_URL`, `ADMIN_EMAIL`, `CONTRASENIA_ADMIN`, `APK_URL` (opcional) y `PORT` (solo en Render). Nunca en `application.properties`.
  * Los tests pasan sin Supabase (H2).
  * **Seguridad de la BD en Supabase (16/12/2026):** todas las tablas de `public` tienen RLS activado, sin políticas y sin permisos para `anon` ni `authenticated`, así que solo se accede a través del backend (entra como `postgres`, que se salta el RLS) o con la clave `service_role`. El aviso "RLS Enabled No Policy" (nivel INFO) es intencionado. Los permisos por defecto de `public` ya no dan acceso a `anon`/`authenticated` en las tablas que cree Hibernate, pero el RLS no se activa solo: **cada tabla nueva hay que activarle el RLS a mano** (`alter table public.<tabla> enable row level security;`) o Supabase volverá a mandar el correo de vulnerabilidad.

* **App Móvil:**
  * Compila y funciona en el Xiaomi de pruebas. La versión publicada es la `v1.7` (contra Render). Para instalar por USB, el Xiaomi necesita "Instalar vía USB" en Opciones de desarrollador (ya activado).
  * **Probar en local:** arrancar el servidor en el PC desde el que se compila, móvil en la misma wifi y ▶ en Android Studio. El cortafuegos de Windows tiene que dejar entrar al puerto 8080 en redes privadas (en el portátil, regla `TrackifyServidorLocal`). El `.env` local tiene `APP_URL` de Render para que los enlaces de los correos abran la app (la BD es la misma, así que el servidor local valida el token). Ojo: por eso los enlaces de verificar y de restablecer la contraseña siempre los procesa **Render**, aunque pruebes en local, así que lo que cambie en esos flujos solo se nota cuando Render tiene el commit desplegado. Si cambia la IP del PC, actualizarla en `build.gradle.kts` y en el `network_security_config.xml` de debug. Pasar de la APK de GitHub/Play a la de Android Studio (o al revés) obliga a desinstalar, por la firma distinta.
  * La carpeta `build` de Gradle va a `C:/AndroidBuilds/Trackify` para evitar bloqueos con OneDrive.
  * **Nombre bajo el icono:** las compiladas en debug se llaman "Pruebas PC" (sobremesa) o "Pruebas portátil"; la release, "Trackify". La del portátil no cambia hasta que se compile otra vez desde allí.
  * **Copia de pruebas en el portátil:** la `.pruebas` del Xiaomi está firmada desde el sobremesa y no se actualiza desde el portátil; este usa otra, `com.jaimeaq.trackify.pruebas.portatil`, que habla con el servidor del portátil por wifi (`192.168.1.41`). Si Windows tiene esa wifi como pública, el cortafuegos no deja entrar al móvil.
  * **Copia de pruebas:** para no pisar la versión firmada instalada, las pruebas por USB usan una copia con otro paquete (`com.jaimeaq.trackify.pruebas`, se le añade el sufijo al compilar, sin tocar el repo). Google solo deja entrar en ella si ese paquete tiene su propio cliente OAuth Android en Google Cloud, con la SHA-1 del `debug.keystore` del PC que la compila; si no, vuelve al login sin dar error y hay que entrar con correo.

* **Hardware ESP32:**
  * Flasheado y probado en `ESP32-D0WD-V3` por `COM3`, enviando tramas de 7 campos por BLE. Probado en la moto el 28/12/2026 con montaje provisional; falta el definitivo.
  * **Placa soldada nueva, `Trackify-6E4CC8`** (27/12/2026): ESP32, MPU y GPS nuevos en placa de prototipos; el montaje de la protoboard sigue entero y la idea es tener dos aparatos. Lleva el firmware actual. Probada por USB en la mesa: el MPU mide sin cortes 35 s quieto (tras repasar la soldadura de SDA, que estaba suelta) y el GPS manda datos, aún sin satélites (dentro de casa). En 2 de 15 reinicios el MPU no contestó al primer intento, pero siguió midiendo; parece cosa de reiniciarlo a media lectura, sin confirmar.
    * **La que va en la moto es `Trackify-B4786C`** (la única dada de alta y vinculada, visto en Supabase el 29/12/2026): soldada con puentes de estaño, sin cables, y probada el 28/12/2026 desde el USB de la moto. **Falta** fijarla de forma definitiva; si se mueve de sitio, recalibrar.
    * **GPS de la `B4786C`: quema y no contesta** (29/12/2026, en mesa por USB; **no enchufarla** hasta arreglarlo). ESP32 y MPU, bien; el GPS no manda ni un dato y sus pines 16 y 17 están como si no hubiera nada conectado.
      * Medido por Jaime: le llegan 3,3 V, quema a los 2 s de enchufarla y el convertidor sigue frío. Separó un punto de estaño (el de V+) que tocaba la placa plana de debajo del GPS y sigue quemando. Entre VCC y masa normalmente no hay continuidad, pero pitó una vez tocando por detrás: puede ser un corto intermitente, sin confirmar.
      * **Mañana, con la placa desenchufada:** puntas fijas en VCC y masa del GPS y presionar por detrás con algo de plástico hasta que vuelva a pitar (un pitido muy corto solo al apoyar las puntas puede ser un condensador cargándose; si se repite o se mantiene, es un corto). Mirar esa zona con lupa y quitar el estaño que roce. Comprobar también que VCC y GND no estén cambiados y la continuidad de TX con el 16 y RX con el 17. Si no aparece nada y sigue quemando, cambiar el módulo GPS (está soldado).
    * **La segunda** (en principio `6E4CC8`, por confirmar): Jaime la va a rehacer mejor. Después, darla de alta, vincularla y calibrarla.
    * **`6E4CC8`: falso contacto por localizar** (29/12/2026, en mesa por USB y con golpecitos). El GPS contesta (0 satélites, dentro de casa) y el MPU no falló ninguna lectura, pero el USB se cortó 3 veces en unos 2 min sin que Jaime desenchufara nada, y el LED del MPU parpadea al tocarlo. En un corte la placa siguió encendida; en otro apareció reiniciada.
      * **Mañana:** con otro cable y otro puerto, mover solo el cable y después tocar solo el MPU, mirando si se apaga solo su LED (repasar sus soldaduras de VCC y GND) o los de toda la placa (cable, conector o alimentación).
      * El error del giróscopo que tiene guardado (-0,01 en los tres ejes) parece de una lectura fallida; se corrige al dejarla quieta con señal GPS.
    * **Para fijarla:** silicona neutra en los cables y las soldaduras (sin tapar antenas, USB ni botones), brida en el ESP32 si va en tiras hembra y separadores a la caja. El convertidor LM2596, el condensador y el fusible, después.

* **Memoria del TFG:** solo existe el borrador del Anexo II; avance de la memoria **por confirmar**.

---

## 6. Problemas abiertos y siguientes pasos

### Problemas abiertos

1. **Render en plan gratuito:** el servidor se duerme tras 15 min sin peticiones y la primera petición tarda (por eso los timeouts de 60 s en la app), y no deja salir correo por SMTP (de ahí Brevo). Para que no se duerma, `GET /api/ping` (público, hace `SELECT 1` para que Supabase tampoco se pause) se llama cada 10 min desde **cron-job.org** (job "ping Trackify", guardando las respuestas; no deja cambiar su `User-Agent`, que parece de navegador) y, de respaldo, desde el workflow `.github/workflows/ping-render.yml` (solo funciona una vez subido a `master`). El 16/12/2026, de 18:30 a 19:20, falló una hora seguida: el 403 era una página "Just a moment…" de Cloudflare (Render va detrás de Cloudflare, que de vez en cuando pone a prueba las IPs de cron-job.org como si fueran bots), y después vinieron respuestas HTML enormes ("salida demasiado grande"). Desde las 19:30 todos los pings dan 200 (revisado el 17/12/2026). Si cron-job.org deshabilita el job por fallos, reactivarlo en su panel. El workflow de respaldo está activo en `master` desde el 16/12/2026 a las 19:29 y lanzado a mano funciona (200), pero en sus primeras 5 h GitHub no lo ejecutó ni una vez por sí solo: con los `schedule` GitHub no garantiza nada (los retrasa o se los salta), así que es un respaldo, no un sustituto de cron-job.org.
2. **Suspensión de Supabase:** en el plan gratuito la BD se pausa tras 7 días sin actividad y hay que pulsar *Restore* en su panel.
3. **Repositorio dentro de OneDrive:** riesgo de conflictos en `.git` y bloqueos de archivos al compilar al alternar entre sobremesa y portátil. Se queda en OneDrive a propósito (es la copia de seguridad de `firma/` y se comparte entre los dos PCs); el `build` de Gradle ya va fuera, a `C:/AndroidBuilds/Trackify`.

### Siguientes pasos recomendados

0. **Arreglar las dos placas** (30/12/2026): el GPS de la `B4786C`, que quema, y el falso contacto de la `6E4CC8`. Pasos en "Hardware ESP32". Sin una de las dos no hay prueba en moto con el dispositivo.
1. **Repetir en moto el mismo tramo con curvas**, una vez con el dispositivo y otra con el móvil, con la `v1.7` (ya instalada en el Xiaomi): sirve para comparar los dos modos y ver si el arreglo de los 46,8° funciona. De paso, el enlace del correo y recuperar la contraseña en Render con la APK firmada.
2. **Repasar en `docs/defensa/estudio-defensa.md` los puntos nuevos del modo móvil** (39 a 44) y los de la inclinación con giróscopo (P9–P12), y los de los bloques de mejoras (P17–P25: modo claro, ajustes, paradas, filtros, miniaturas y recorte de foto).
3. **Pasar al firmware el arreglo del GPS** (`actualizarTumbadaGps()`, ver "Salida a Berrocal del 28/12/2026") y cargarlo por USB; recordatorio el 30/12/2026 a las 11:00.
4. **Montaje del hardware** (caja estanca, fusible y Buck a 5V); las pruebas en moto sirven de validación y de capítulo de resultados.
5. **Play Console (después del TFG, decidido el 27/12/2026):** subir la última versión, declarar el servicio en primer plano de ubicación y empezar la prueba cerrada (12 testers, 14 días) para pedir acceso a producción. Entonces, pasar Render a **Starter** (~7 $/mes, no se duerme) y dejar un ping cada pocas horas para que Supabase no se pause; hasta ese momento se sigue gratis con el ping. Si algún día hay dominio propio, comprarlo antes de tener más usuarios, porque la URL va en la APK y en los App Links.
6. **Redacción de la memoria del TFG.**

---

## 7. Mis preferencias de trabajo

* **Comunicación directa y práctica:** respuestas al grano, tono cercano e informal, con ejemplos concretos y sin rodeos teóricos.
* **Enfoque MVP y pragmatismo:** que el flujo principal funcione de forma limpia y estable antes de añadir complejidad; nada de sobreingeniería.
* **Evitar complejidad de bajo nivel innecesaria:** encapsular la fontanería (como los callbacks BLE de Android) y centrarse en la lógica propia, con código modularizado en funciones legibles.
* **Control explícito antes de editar archivos:** explicar qué archivos se van a modificar y por qué, esperar confirmación del plan completo y luego hacerlo todo seguido.
* **Entorno habitual:** desde casa, alternando entre PC de sobremesa y portátil con Windows, con IntelliJ IDEA (backend), Android Studio (app), Arduino IDE (ESP32) y asistentes IA (Claude Code, Antigravity).
