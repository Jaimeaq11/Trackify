# Modo móvil de captura — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Grabar rutas solo con el móvil (GPS + giróscopo), con la fuente elegida sola, el medidor de aguja en Telemetría y el máximo de inclinación a izquierda y derecha en cada ruta.

**Architecture:** Una interfaz `FuenteTelemetria` con dos implementaciones (`ConexionBle`, lo actual, y `SensoresMovil`, nueva) que producen la misma `Telemetria` con signo. `GrabacionRuta`, `GrabacionService` y `TelemetriaFragment` hablan con la fuente de la ruta. La lógica con números (fórmula, picos, colores, elección de fuente) va en piezas puras con tests unitarios; el backend suma `origen` y los dos máximos a `Ruta`.

**Tech Stack:** Android (Kotlin, Material 3, `SensorManager`, `LocationManager`, JUnit 4), Spring Boot 4 (JPA, Validation, MockMvc + H2), Thymeleaf.

**Spec:** `docs/superpowers/specs/2026-12-16-modo-movil-design.md` (leerla entera antes de empezar).

## Global Constraints

- Rama `feature/modo-movil`; commits con el formato de `CLAUDE.md`: título `commit <N>:` (siguiente número tras el más alto de `git log -n 15 --oneline`; el último es `commit 33:`), línea en blanco, cuerpo en español con viñetas `- ` en minúscula, **sin** línea `Co-Authored-By`.
- Antes de editar archivos, decir a Jaime qué archivos se tocan en la tarea y por qué; con su OK al plan completo se hace todo seguido (no preguntar archivo por archivo).
- UI Android siguiendo la skill `android-material3` (`.claude/skills/android-material3/`).
- Sin dependencias nuevas en Android: GPS con `LocationManager` (proveedor `GPS_PROVIDER`, 1000 ms), giróscopo `Sensor.TYPE_GYROSCOPE` con `SENSOR_DELAY_GAME` (~20 ms), gravedad `Sensor.TYPE_GRAVITY` (si no existe, acelerómetro con paso bajo).
- Convención de signo en toda la app: **derecha = positivo, izquierda = negativo** (igual que el firmware).
- Los puntos (`PuntoRequest.inclinacion`) y `inclinacionMaxima` se guardan **sin signo**, como ahora.
- `origen`, `inclinacionMaxIzquierda` e `inclinacionMaxDerecha` son obligatorios; el código no contempla rutas sin ellos.
- Solo ubicación "mientras se usa la app"; nunca `ACCESS_BACKGROUND_LOCATION`.
- Toda ruta nueva tiene moto (spec §5.1 bis).
- Colores del medidor: `#4ADE80` (0°), `#FACC15` (22°), `#FB923C` (38°), `#F87171` (52° o más); escala ±60°.
- Los tests del backend (`mvn -B test` en `TrackifyBackend`) y de Android (`gradlew testDebugUnitTest` en `AndroidStudio`) en verde al cerrar cada tarea.
- Ninguna tabla nueva en Supabase (si apareciera una, activarle RLS a mano).

## Review Focus

1. **Iniciar con el móvil sin conexión a Internet y sin motos en caché**: la ruta debe empezar igual (la moto se resuelve al guardar, que ya necesita red), no bloquear con un error. → test `sinRedYSinCacheSeIniciaYSeResuelveAlGuardar` en Task 8.
2. **Recuperar una ruta del móvil tras matar la app**: al volver debe seguir con `SensoresMovil`, no ponerse a buscar el dispositivo. → test `origenSeLeeDelTextoGuardado` en Task 5 + comprobación manual en Task 7.
3. **Empezar sin señal GPS todavía**: velocidad 0 y posición (0,0) hasta el primer fix; la tumbada debe ser 0, no `NaN`, y esos puntos no suman distancia. → test `sinVelocidadLaTumbadaEsCero` en Task 6.
4. **Curva a la izquierda**: la aguja va a la izquierda pero el punto guardado y la inclinación máxima salen en positivo. → test `puntoGuardaElPicoSinSigno` en Task 5.
5. **Pulsar "Grabar con el móvil" mientras se está buscando el dispositivo**: hay que cortar la búsqueda BLE y que no siga reconectando durante la ruta. → test `grabarConMovilConDispositivoSinConectarNoReconecta` en Task 8 (sobre la decisión) + paso manual.

---

### Task 1: Backend — `origen` y máximos por lado en `Ruta`

**Files:**
- Create: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/models/Origen.java`
- Modify: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/models/Ruta.java`
- Modify: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/DTO/NuevaRutaDTO.java`
- Modify: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/controllers/RutaController.java`
- Modify: `TrackifyBackend/src/test/java/com/jaime/trackifybackend/controllers/ApiTestBase.java` (JSON de `guardarRuta`)
- Modify: `TrackifyBackend/src/test/java/com/jaime/trackifybackend/DTO/EstadisticasTest.java` (rutas de prueba con `origen`)
- Test: `TrackifyBackend/src/test/java/com/jaime/trackifybackend/controllers/RutaControllerTest.java`

**Interfaces:**
- Produces: `enum Origen { DISPOSITIVO, MOVIL }`; en `Ruta`: `@Enumerated(EnumType.STRING) @Column(nullable = false) Origen origen`, `double inclinacionMaxIzquierda`, `double inclinacionMaxDerecha` (los tres salen en el JSON del listado). En `NuevaRutaDTO`: `@NotNull Origen origen`, `@NotNull Double inclinacionMaxIzquierda`, `@NotNull Double inclinacionMaxDerecha`.

- [ ] **Step 1: Tests que fallan** en `RutaControllerTest`:
  - `guardarRutaConOrigenYLados`: `guardarRuta` (JSON base con `"origen": "MOVIL", "inclinacionMaxIzquierda": 38.0, "inclinacionMaxDerecha": 41.5`) → `GET /api/rutas` devuelve `$[0].origen == "MOVIL"`, `$[0].inclinacionMaxIzquierda == 38.0`, `$[0].inclinacionMaxDerecha == 41.5`.
  - `sinOrigenDa400`: el mismo JSON sin `origen` → `status().isBadRequest()` y no se guarda ninguna ruta (`rutaRepository.count() == 0` para ese usuario).
  - `sinLadosDa400`: sin `inclinacionMaxDerecha` → 400.
- [ ] **Step 2:** `cd TrackifyBackend && mvn -B test -Dtest=RutaControllerTest` → FALLAN (campos inexistentes).
- [ ] **Step 3:** Crear `Origen`, añadir los campos a `Ruta` y al DTO, `@Valid @RequestBody` en `guardarRuta` y copiar los tres campos a la entidad. Añadir los tres campos al JSON de `ApiTestBase.guardarRuta` (`"origen": "DISPOSITIVO"`, izquierda `30.0`, derecha `41.5`) y `setOrigen(Origen.DISPOSITIVO)` en las rutas que construye `EstadisticasTest`.
- [ ] **Step 4:** `mvn -B test` → todo PASA.
- [ ] **Step 5: Commit** (`commit 34:` — origen y máximos por lado en las rutas del backend).

### Task 2: Backend — récords por lado y origen en la web

**Files:**
- Modify: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/DTO/Estadisticas.java`
- Modify: `TrackifyBackend/src/main/resources/templates/app/ruta.html`, `app/perfil.html`, `fragments/rutas.html`, `app/panel.html` (si muestra los récords)
- Modify: `TrackifyBackend/src/main/java/com/jaime/trackifybackend/controllers/MotoRestController.java` (stats por moto en `/api/motos/{id}`)
- Test: `TrackifyBackend/src/test/java/com/jaime/trackifybackend/DTO/EstadisticasTest.java`

**Interfaces:**
- Consumes: campos de Task 1.
- Produces: `Estadisticas` con dos componentes nuevos `double inclinacionMaxIzquierda, double inclinacionMaxDerecha` (justo tras `inclinacionMaxima`); en el JSON de stats de moto, claves `inclinacionMaxIzquierda` e `inclinacionMaxDerecha`.

- [ ] **Step 1: Tests que fallan** en `EstadisticasTest`:
  - `recordsPorLado`: rutas con (izq 30, der 41) y (izq 45, der 20) → `inclinacionMaxIzquierda == 45.0`, `inclinacionMaxDerecha == 41.0`.
  - `sinRutasLosRecordsPorLadoSonCero`: lista vacía → los dos en `0.0`.
- [ ] **Step 2:** `mvn -B test -Dtest=EstadisticasTest` → FALLA.
- [ ] **Step 3:** Añadir los dos récords a `Estadisticas.de` y a las stats por moto. En la web:
  - `ruta.html`: bajo la inclinación máxima, "Izquierda {izq} · Derecha {der}" con `@formato.inclinacion`;
  - `perfil.html`: dos récords más, "Mejor tumbada a la izquierda" y "a la derecha";
  - `fragments/rutas.html`: icono de origen en cada tarjeta (móvil o moto), con `title` "Grabada con el móvil" / "Grabada con el dispositivo". Mismo estilo de chips que ya usa la plantilla.
- [ ] **Step 4:** `mvn -B test` → PASA. Arrancar en local **no** hasta la Task 4.
- [ ] **Step 5: Commit** (`commit 35:`).

### Task 3: Android — `Telemetria` con signo y máximos por lado

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/Telemetria.kt`
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/MaximosLado.kt`
- Modify: `ConexionBle.kt` (quitar la data class de dentro), `GrabacionRuta.kt`, `TelemetriaFragment.kt`, `GrabacionService.kt` (referencias a `ConexionBle.Telemetria` → `Telemetria`)
- Modify: `ApiService.kt` (`NuevaRutaRequest` y `RutaResponse`)
- Test: `AndroidStudio/app/src/test/java/com/example/trackifyandroidstudio/TramaTest.kt`, `MaximosLadoTest.kt` (nuevo)

**Interfaces:**
- Produces:
  - `data class Telemetria(latitud: Double, longitud: Double, velocidad: Double, inclinacion: Double, maxInclinacion2s: Double)` de primer nivel, **con signo**, con `companion fun desdeTrama(trama: String): Telemetria?`.
  - `class MaximosLado { val izquierda: Double; val derecha: Double; fun registrar(inclinacion: Double); fun reiniciar() }` (los dos en positivo).
  - `enum class Origen { DISPOSITIVO, MOVIL }` en `Telemetria.kt`.
  - `NuevaRutaRequest` con `origen: String` (`Origen.name`), `inclinacionMaxIzquierda: Double`, `inclinacionMaxDerecha: Double`. `RutaResponse` con `origen: String = "DISPOSITIVO"`, `inclinacionMaxIzquierda: Double = 0.0`, `inclinacionMaxDerecha: Double = 0.0`.

- [ ] **Step 1: Tests que fallan:**
  - `TramaTest.inclinacionALaIzquierdaSeGuardaEnPositivo` pasa a `inclinacionALaIzquierdaConservaElSigno`: `"…,60.0,-28.0,-35.5"` → `inclinacion == -28.0`, `maxInclinacion2s == -35.5`. Cambiar `ConexionBle.Telemetria` por `Telemetria` en todo el test.
  - `MaximosLadoTest.cadaLadoGuardaSuMaximo`: registrar −41, +35, −28 → `izquierda == 41.0`, `derecha == 35.0`.
  - `MaximosLadoTest.sinCurvasAUnLadoEsCero`: solo +20 → `izquierda == 0.0`.
- [ ] **Step 2:** `cd AndroidStudio && ./gradlew testDebugUnitTest` → FALLA.
- [ ] **Step 3:** Mover `Telemetria`, quitar los `abs` de `desdeTrama`, crear `MaximosLado`. En `TelemetriaFragment` el número sigue mostrando `abs(inclinacion)` hasta la Task 9.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` → PASA.
- [ ] **Step 5: Commit** (`commit 36:`).

### Task 4: Borrar las rutas antiguas y arrancar el backend nuevo

Sin código. **Antes de arrancar por primera vez el backend de esta rama contra Supabase.**

- [ ] **Step 1:** Contar lo que se va a borrar con `execute_sql` (MCP de Supabase): `select count(*) from ruta`, `from datos`, `from foto_ruta`, y listar los archivos de `fotos/rutas/` en Storage.
- [ ] **Step 2: Pedir confirmación a Jaime** con esos números: se borran todas las rutas de todos los usuarios, sus puntos, sus fotos y los archivos de `fotos/rutas/`; **no se puede deshacer**. Sin un sí explícito, parar aquí.
- [ ] **Step 3:** Con el sí: `delete from foto_ruta; delete from datos; delete from ruta;` y borrar los archivos de `fotos/rutas/`. Comprobar que los tres conteos dan 0.
- [ ] **Step 4:** Arrancar el backend en local (`arrancar-servidor.bat`) y comprobar en Supabase que `ruta` tiene las columnas `origen`, `inclinacion_max_izquierda`, `inclinacion_max_derecha` y que `ruta` sigue con RLS activado (`select relrowsecurity from pg_class where relname = 'ruta'` → `true`).
- [ ] **Step 5:** Avisar a Jaime: desde aquí la APK de Render (código viejo) no puede guardar rutas, porque no manda `origen`, hasta fusionar el PR. No hay usuarios reales, así que se acepta.

### Task 5: Android — interfaz `FuenteTelemetria` con `ConexionBle`

Refactor sin cambio de comportamiento en el modo dispositivo.

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/FuenteTelemetria.kt`
- Modify: `ConexionBle.kt`, `GrabacionRuta.kt`, `GrabacionService.kt`, `TelemetriaFragment.kt`, `CalibracionActivity.kt` / `VincularDispositivoActivity.kt` (solo si usan `Observador`)
- Test: `AndroidStudio/app/src/test/java/com/example/trackifyandroidstudio/GrabacionRutaTest.kt`

**Interfaces:**
- Consumes: `Telemetria`, `Origen`, `MaximosLado` (Task 3).
- Produces:
  ```kotlin
  interface ObservadorFuente {
      fun onEstadoFuente(fuente: FuenteTelemetria) {}
      fun onTelemetria(telemetria: Telemetria) {}
  }
  interface FuenteTelemetria {
      val origen: Origen
      val lista: Boolean            // está dando datos
      val textoEstado: String       // para la pantalla y la notificación
      val esError: Boolean
      val tipoServicio: Int         // ServiceInfo.FOREGROUND_SERVICE_TYPE_*
      fun añadirObservador(o: ObservadorFuente)
      fun quitarObservador(o: ObservadorFuente)
      fun empezar()                 // al iniciar o reanudar la ruta
      fun parar()                   // al pausar/terminar
  }
  ```
  - `ConexionBle : FuenteTelemetria` (`origen = DISPOSITIVO`, `tipoServicio = CONNECTED_DEVICE`, `empezar()` = reconectar si hace falta, `parar()` = nada, la conexión sigue como ahora). `ConexionBle.Observador` pasa a extender `ObservadorFuente` y conserva `onEstado(Estado)` y `onCalibracion`.
  - `GrabacionRuta`: `val fuente: FuenteTelemetria?`, `val origen: Origen?`, `fun iniciar(origen: Origen)`, `val maximos: MaximosLado`; guarda `origen.name` en las prefs `ruta_en_curso` y lo recupera en `cargarDeDisco`; `ConexionBle.mantenerConexion = { mantenerConexionPara(grabando, origen) }`.
  - `fun mantenerConexionPara(grabando: Boolean, origen: Origen?): Boolean` (de primer nivel en `GrabacionRuta.kt`) = `grabando && origen == Origen.DISPOSITIVO`.
  - `fun Origen.Companion.desdeTexto(texto: String?): Origen?` (o función de primer nivel `origenDesdeTexto`) para leer las prefs.
  - `fun puntoDesde(t: Telemetria, hora: String): PuntoRequest` (de primer nivel en `GrabacionRuta.kt`) con `inclinacion = abs(t.maxInclinacion2s)`.

- [ ] **Step 1: Tests que fallan** en `GrabacionRutaTest`:
  - `puntoGuardaElPicoSinSigno`: `puntoDesde(Telemetria(37.0, -6.9, 60.0, -30.0, -41.0), "…")` → `inclinacion == 41.0`.
  - `origenSeLeeDelTextoGuardado`: `"MOVIL"` → `MOVIL`, `"DISPOSITIVO"` → `DISPOSITIVO`, `null` y `"otro"` → `null`.
- [ ] **Step 2:** `./gradlew testDebugUnitTest` → FALLA.
- [ ] **Step 3:** Implementar. `GrabacionRuta` se suscribe a la fuente de la ruta en `iniciar`/`reanudar`/`cargarDeDisco`, llama a `maximos.registrar(t.inclinacion)` en **cada** telemetría y sigue guardando un punto cada 2 s. `GrabacionService` usa `fuente.tipoServicio` en `startForeground` y `fuente.textoEstado` en la notificación. `TelemetriaFragment` llama a `GrabacionRuta.iniciar(Origen.DISPOSITIVO)` y manda `origen` y los máximos en `NuevaRutaRequest`.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` → PASA. Manual con el ESP32 contra el servidor local: conectar, grabar 2 min, cortar el Bluetooth del móvil y volver a encenderlo (reconecta), guardar → la ruta llega con `origen = DISPOSITIVO` y sus dos máximos.
- [ ] **Step 5: Commit** (`commit 37:`).

### Task 6: Android — cálculo de la tumbada con el giróscopo (puro)

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/CalculoTumbada.kt`
- Test: `AndroidStudio/app/src/test/java/com/example/trackifyandroidstudio/CalculoTumbadaTest.kt`

**Interfaces:**
- Produces:
  - `object CalculoTumbada { const val G = 9.81; const val VELOCIDAD_MIN_MS = 2.8; fun giroVertical(giro: FloatArray, gravedad: FloatArray): Double; fun tumbadaGrados(velocidadMs: Double, giroVerticalRadS: Double): Double }`.
    - `giroVertical` = producto escalar de `giro` con `gravedad` normalizada (Android: `TYPE_GRAVITY` apunta hacia arriba, y el giro es positivo en sentido antihorario mirado desde arriba, así que **una curva a la derecha da `giroVertical` negativo**).
    - `tumbadaGrados` = `toDegrees(asin(clamp(-v·ω'/G, -1, 1)))`; `0.0` si `v < VELOCIDAD_MIN_MS` (≈10 km/h) o si el resultado no es finito.
  - `class CorreccionGiro { fun muestra(giro: FloatArray, parado: Boolean); fun corregir(giro: FloatArray): FloatArray }`: media de las muestras con la moto parada (velocidad del GPS < 1 km/h durante ≥ 2 s) restada a cada lectura; sin muestras todavía, no corrige.
  - `class PicoVentana(val ventanaMs: Long = 2000) { fun registrar(valor: Double, ahoraMs: Long): Double }`: devuelve el valor con más magnitud (conservando su signo) de la ventana actual, que se reinicia cada `ventanaMs`, como el firmware.
  - `class FiltroPasoBajo(val alfa: Double) { fun filtrar(valor: Double): Double }`, con `alfa = 0.15` para `giroVertical` (decisión del plan; ajustable tras la prueba en moto).

- [ ] **Step 1: Tests que fallan** en `CalculoTumbadaTest`:
  - `curvaA45GradosALaDerecha`: v = 20 m/s, giro vertical real ω = G·tan45°/20 = 0.4905 rad/s, visto por el móvil tumbado ω' = −ω·cos45° = −0.3468 → `tumbadaGrados(20.0, -0.3468) ≈ 45.0` (±0.2).
  - `curvaALaIzquierdaEsNegativa`: `tumbadaGrados(20.0, 0.3468) ≈ -45.0`.
  - `sinVelocidadLaTumbadaEsCero`: `tumbadaGrados(0.0, -0.5) == 0.0` y `tumbadaGrados(2.0, -0.5) == 0.0`.
  - `cocienteFueraDeRangoNoDaNaN`: `tumbadaGrados(40.0, -5.0) == 90.0`.
  - `giroVerticalNoDependeDeComoEsteElMovil`: gravedad `(0, 0, 9.81)` y giro `(0, 0, -0.3)` → −0.3; gravedad `(9.81, 0, 0)` y giro `(-0.3, 0, 0)` → −0.3.
  - `correccionRestaElErrorEnReposo`: 10 muestras paradas de `(0.01, 0, 0)` → `corregir((0.31, 0, 0))[0] ≈ 0.30`.
  - `picoVentanaConservaSignoYSeReinicia`: registrar −20 (t=0), +15 (t=500), −35 (t=1000) → −35; a t=2100 registrar +5 → 5.
- [ ] **Step 2:** `./gradlew testDebugUnitTest` → FALLA.
- [ ] **Step 3:** Implementar en `CalculoTumbada.kt`.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` → PASA.
- [ ] **Step 5: Commit** (`commit 38:`).

### Task 7: Android — `SensoresMovil`, permisos y servicio de ubicación

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/SensoresMovil.kt`
- Modify: `AndroidStudio/app/src/main/AndroidManifest.xml`, `GrabacionService.kt`, `GrabacionRuta.kt` (elegir `SensoresMovil` para `Origen.MOVIL`), `ConexionBle.kt` (comentario de los permisos)

**Interfaces:**
- Consumes: `FuenteTelemetria` (Task 5), `CalculoTumbada`, `CorreccionGiro`, `PicoVentana`, `FiltroPasoBajo` (Task 6).
- Produces: `object SensoresMovil : FuenteTelemetria` con `fun inicializar(context: Context)`, `val permisos: Array<String>` (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`), `fun tienePermisos(context): Boolean`, `fun ubicacionApagada(context): Boolean`, `val tieneGiroscopio: Boolean`, `enum class Estado(val texto: String, val esError: Boolean)` con `SIN_PERMISO`, `UBICACION_APAGADA`, `ESPERANDO_GPS("Esperando señal GPS…")`, `LISTO("Midiendo con el móvil")`, `SIN_GIROSCOPIO("Este móvil no tiene giróscopo: se graba sin inclinación", true)`. `origen = MOVIL`, `tipoServicio = FOREGROUND_SERVICE_TYPE_LOCATION`.

- [ ] **Step 1:** Manifest:
  - quitar `maxSdkVersion="30"` de `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION` (comentario: BLE en ≤11 y modo móvil);
  - añadir `FOREGROUND_SERVICE_LOCATION`;
  - servicio con `android:foregroundServiceType="connectedDevice|location"`;
  - `<uses-feature android:name="android.hardware.sensor.gyroscope" android:required="false" />`.
- [ ] **Step 2:** `SensoresMovil`:
  - **`empezar()`:**
    - registra `GPS_PROVIDER` a 1000 ms / 0 m y el giróscopo con `SENSOR_DELAY_GAME`;
    - registra la gravedad con `TYPE_GRAVITY`; si no existe, acelerómetro con `FiltroPasoBajo(0.1)` por eje.
  - **Por cada muestra del giróscopo:**
    1. corregir el error;
    2. calcular `giroVertical` y filtrarlo;
    3. calcular `tumbadaGrados` con la última velocidad del GPS;
    4. pasarlo por `PicoVentana`;
    5. emitir `Telemetria(lat, lon, velocidadKmh, tumbada, pico)` en el hilo principal.
  - **Sin fix todavía:** lat/lon en 0,0 y velocidad 0.
  - **Sin giróscopo:** emite con el GPS (1 vez/s) e inclinación 0, en estado `SIN_GIROSCOPIO`.
  - **`parar()`:** quita todos los listeners.
- [ ] **Step 3:** `GrabacionService.onStartCommand`:
  - si `startForeground` falla con la fuente `MOVIL` (relanzado en segundo plano por `START_STICKY`), parar sin fallar;
  - publicar una notificación normal en un canal nuevo `grabacion_parada`: título "La grabación se ha parado", texto "Abre Trackify para seguir", que abre la app;
  - `GrabacionRuta` sigue en disco como grabando; al abrir la app, `asegurarEnMarcha()` la retoma con la lógica de 30 min que ya existe.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` y `./gradlew assembleDebug` → PASAN.
- [ ] **Step 5:** Manual en el Xiaomi:
  - con un botón temporal de depuración o desde la Task 8, grabar 2 min andando con el móvil y la pantalla apagada: la notificación muestra "Esperando señal GPS…" y luego "Midiendo con el móvil";
  - matar la app desde Ajustes → Forzar detención, volver a abrirla: la ruta sigue con el móvil y no busca el dispositivo.
- [ ] **Step 6: Commit** (`commit 39:`).

### Task 8: Android — elegir la fuente, moto obligatoria y diálogo de guardar

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/EleccionFuente.kt`
- Modify: `TelemetriaFragment.kt`, `res/layout/fragment_telemetria.xml`, `SessionManager.kt`, `MotosActivity.kt` (rellenar la caché de motos al cargar la lista)
- Test: `AndroidStudio/app/src/test/java/com/example/trackifyandroidstudio/EleccionFuenteTest.kt`

**Interfaces:**
- Consumes: `GrabacionRuta.iniciar(origen)`, `SensoresMovil` (Task 7), `ConexionBle`.
- Produces:
  - `enum class AccionIniciar { GRABAR_DISPOSITIVO, GRABAR_MOVIL, PREGUNTAR_CONECTAR, PEDIR_MOTO }`.
  - `object EleccionFuente { fun alPulsarIniciar(tieneDispositivos: Boolean, dispositivoConectado: Boolean, motosEnCache: Int?): AccionIniciar; fun motoAlGuardar(motos: List<Long>, ultimaMovil: Long?): MotoAlGuardar }` con `motosEnCache = null` si no se sabe.
  - `sealed interface MotoAlGuardar { data class Directa(val id: Long); data class Elegir(val preseleccion: Long); object Ninguna }`.
  - `SessionManager`: `guardarMotos(ids: List<Long>)`, `obtenerMotos(): List<Long>?` (`null` si nunca se cargaron), `guardarUltimaMotoMovil(id: Long)`, `obtenerUltimaMotoMovil(): Long?`.

- [ ] **Step 1: Tests que fallan** en `EleccionFuenteTest`:
  - `sinDispositivoYConMotoGrabaConElMovil`: `(false, false, 1)` → `GRABAR_MOVIL`.
  - `conDispositivoConectadoGrabaConElDispositivo`: `(true, true, 0)` → `GRABAR_DISPOSITIVO`.
  - `conDispositivoSinConectarPregunta`: `(true, false, 1)` → `PREGUNTAR_CONECTAR`.
  - `sinDispositivoYSinMotosPideMoto`: `(false, false, 0)` → `PEDIR_MOTO`.
  - `sinRedYSinCacheSeIniciaYSeResuelveAlGuardar`: `(false, false, null)` → `GRABAR_MOVIL`.
  - `grabarConMovilConDispositivoSinConectarNoReconecta`: `mantenerConexionPara(true, Origen.MOVIL) == false` y `mantenerConexionPara(true, Origen.DISPOSITIVO) == true` (función de la Task 5).
  - `motoAlGuardar`:
    - `[7]` → `Directa(7)`;
    - `[3,7]` con última 7 → `Elegir(7)`;
    - `[3,7]` con última 9 → `Elegir(3)`;
    - `[]` → `Ninguna`.
- [ ] **Step 2:** `./gradlew testDebugUnitTest` → FALLA.
- [ ] **Step 3:** Implementar `EleccionFuente` y conectarlo en `TelemetriaFragment` (spec §5.1, §5.1 bis y §5.7):
  - **Antes de decidir:** refrescar la caché de motos con `obtenerMotos()` al abrir la pantalla.
  - **Botón Iniciar:** habilitado siempre, salvo mientras se sube una ruta. Bajo él, el texto "📱 Se medirá con el móvil" o "🏍 Se medirá con tu dispositivo"; durante la ruta, "Se mide con…".
  - **`PREGUNTAR_CONECTAR`:** diálogo "Tu dispositivo no está conectado" con los botones **Conectar** (el flujo actual de `conectarDispositivo()`) y **Grabar con el móvil** (`ConexionBle.desconectar()` y a grabar con el móvil).
  - **`PEDIR_MOTO`:** diálogo "Antes de tu primera ruta, dinos qué moto llevas", que abre `MotoFormActivity` con `registerForActivityResult`. Con `RESULT_OK`, refrescar la caché y volver a llamar a `alPulsarIniciar`.
  - **Grabar con el móvil:**
    1. pedir `SensoresMovil.permisos` y luego notificaciones (como ahora);
    2. si la ubicación del sistema está apagada, snackbar con "Activar" (`ACTION_LOCATION_SOURCE_SETTINGS`);
    3. snackbar "Para más precisión, sujeta el móvil al manillar";
    4. `GrabacionRuta.iniciar(Origen.MOVIL)`.
  - **Diálogo Guardar con origen `MOVIL`:**
    1. pedir las motos a la API;
    2. con `Elegir`, campo "Moto" (desplegable de Material 3 con las motos) entre el nombre y las notas;
    3. mandar `motoId` y guardar la elegida con `guardarUltimaMotoMovil`;
    4. con `Ninguna`, guardar sin moto;
    5. si falla la API, usar la caché, y si no hay caché, `motoId = null`.
  - **El aviso "Vincula tu dispositivo…"** se queda, pero ya no bloquea Iniciar.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` y `assembleDebug` → PASAN.
- [ ] **Step 5:** Manual, contra el servidor local: los tres casos de la tabla §5.1, cuenta nueva sin motos (aviso → formulario → inicia), con una moto (sin campo), con dos (campo con la última elegida) y "Grabar con el móvil" mientras busca el dispositivo (deja de buscar).
- [ ] **Step 6: Commit** (`commit 40:`).

### Task 9: Android — medidor de aguja

**Files:**
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/MedidorInclinacion.kt`
- Create: `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/ColorTumbada.kt`
- Modify: `res/layout/fragment_telemetria.xml` (el `tvInclinacion` de 68 sp pasa a ser el número bajo el medidor), `TelemetriaFragment.kt`
- Test: `AndroidStudio/app/src/test/java/com/example/trackifyandroidstudio/ColorTumbadaTest.kt`

**Interfaces:**
- Consumes: `Telemetria.inclinacion` con signo (Task 3).
- Produces: `object ColorTumbada { fun argb(grados: Double): Int }` (interpola por tramos `#4ADE80`@0 → `#FACC15`@22 → `#FB923C`@38 → `#F87171`@52, usando el valor absoluto, y rojo a partir de 52); `class MedidorInclinacion(context, attrs) : View` con `var objetivo: Double` (grados con signo) que se acerca al valor mostrado en cada frame (`postInvalidateOnAnimation`, suavizado exponencial con factor 0.15 por frame, como la maqueta) y deja de animar cuando la diferencia es menor de 0,05°.

- [ ] **Step 1: Tests que fallan** en `ColorTumbadaTest`: `argb(0.0) == 0xFF4ADE80.toInt()`, `argb(22.0) == 0xFFFACC15.toInt()`, `argb(-38.0) == 0xFFFB923C.toInt()`, `argb(70.0) == 0xFFF87171.toInt()`, y `argb(11.0)` igual a la mezcla a medias de verde y amarillo (cada canal ±1).
- [ ] **Step 2:** `./gradlew testDebugUnitTest` → FALLA.
- [ ] **Step 3:** Implementar. El dibujo copia la cabina de `landing.html`, sin la moto:
  - arco de −60° a +60° con 0° arriba: pista oscura y trazo con el degradado fijo de la web;
  - etiquetas "60°", "0°" y "60°";
  - aguja desde el centro con `ColorTumbada.argb` y un círculo en el eje.
  
  Debajo, el número (`Formato.inclinacion(abs)`) con ese mismo color, y "Izquierda", "Recto" (< 2°) o "Derecha". El fragment pone `medidor.objetivo = t.inclinacion` en `onTelemetria`. Seguir `android-material3`: colores del tema para la pista y los textos, y `contentDescription` con los grados y el lado.
- [ ] **Step 4:** `./gradlew testDebugUnitTest` y `assembleDebug` → PASAN. Manual: con el ESP32 (200 ms) y con el móvil, la aguja se mueve sin saltos y cambia de color poco a poco. Hacer una captura para Jaime.
- [ ] **Step 5: Commit** (`commit 41:`).

### Task 10: Android — origen y lados en historial, detalle y perfil

**Files:**
- Modify: `RutaAdapter.kt` + su layout de tarjeta, `RutaDetalleActivity.kt` + `activity_ruta_detalle.xml`, `PerfilFragment.kt` + su layout, `MotoDetalleActivity.kt` (stats por moto)

**Interfaces:**
- Consumes: `RutaResponse.origen`, `inclinacionMaxIzquierda`, `inclinacionMaxDerecha` (Task 3); claves nuevas de stats por moto (Task 2).

- [ ] **Step 1:** Mostrar:
  - **historial:** icono de origen en cada tarjeta (Material Symbols `smartphone` / `two_wheeler`, con `contentDescription`);
  - **detalle de la ruta:** "Izquierda 41° · Derecha 35°" bajo la inclinación máxima;
  - **perfil:** dos récords más en la tarjeta de estadísticas, "Mejor tumbada izquierda" y "derecha", con el máximo de `rutas`;
  - **detalle de moto:** los mismos dos récords.
- [ ] **Step 2:** `./gradlew testDebugUnitTest` y `assembleDebug` → PASAN. Manual: una ruta del móvil y otra del dispositivo se distinguen en el historial, y los números cuadran con la web.
- [ ] **Step 3: Commit** (`commit 42:`).

### Task 11: Documentación y PR

**Files:**
- Modify: `traspaso-trackify.md`, `docs/defensa/estudio-defensa.md` (ignorado en git: no entra en el commit)

- [ ] **Step 1:** Traspaso con el estado actual:
  - el modo móvil hecho, y lo que queda: prueba en moto de los dos modos, móvil en el manillar frente al bolsillo, y ajustar el filtro (`alfa`) y `VELOCIDAD_MIN_MS` con lo que salga de la prueba;
  - el giróscopo del firmware como siguiente fase;
  - la declaración del servicio de ubicación en Play Console;
  - la idea de guardar el lado por punto;
  - quitar del traspaso lo que ya no aplica (el plan del modo móvil como pendiente, el "sin diseño").
- [ ] **Step 2:** En `estudio-defensa.md`, pasar los puntos P3–P8 a la lista principal tal como dice su cabecera. Sin marcarlos como sabidos.
- [ ] **Step 3:** `cd TrackifyBackend && mvn -B test` y `cd AndroidStudio && ./gradlew testDebugUnitTest` → PASAN.
- [ ] **Step 4: Commit** (`commit 43:`) y `git push`.
- [ ] **Step 5:** `gh pr create --base master` con título "Modo móvil de captura". Cuerpo:
  - qué hace;
  - cómo se ha probado (tests y pruebas manuales de las Tasks 5, 7, 8 y 9);
  - lo pendiente (la prueba en moto y lo de la Task 4: la APK de Render no guarda rutas hasta fusionar).
  
  Esperar a que los tests de Actions estén en verde y al OK de Jaime para `gh pr merge --merge --delete-branch`.
