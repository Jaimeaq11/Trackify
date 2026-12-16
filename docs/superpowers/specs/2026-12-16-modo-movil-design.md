# Modo móvil de captura — diseño

> 16/12/2026 · rama `feature/modo-movil` · estado: borrador para aprobar

## 1. Para qué

Que cualquiera pueda grabar rutas con Trackify **sin el dispositivo** (el ESP32), solo con el GPS y los sensores del móvil. Así la app sirve sin hardware y puede ir a Play Store con testers reales (prueba cerrada de 12 personas durante 14 días). En la misma rama entran dos mejoras de la pantalla de Telemetría y de los datos que salen de tener el lado de la tumbada: el **medidor de aguja** y el **máximo a izquierda y derecha por separado**.

## 2. Objetivos, lo que no entra y lo que sería un fracaso

**Objetivos**
- Grabar una ruta completa con el móvil (en el manillar, el bolsillo o la chaqueta) con inclinación, velocidad y recorrido, sin calibrar nada.
- Elegir la fuente sin preguntar en el caso normal (sin dispositivo vinculado, siempre el móvil).
- Que la inclinación en pantalla se vea fluida, sin saltos, en los dos modos (pensado también para grabar vídeos para redes).
- Guardar con cada ruta su `origen` y su máximo de inclinación a la izquierda y a la derecha.

**No entra (en esta rama)**
- La inclinación con giróscopo **en el firmware** del ESP32 (fase siguiente, puntos P9–P12 de la defensa).
- Cambiar de fuente a mitad de ruta (si el dispositivo se desconecta, sigue intentando reconectar como ahora).
- Guardar el lado en cada punto, ni gráficas o mapas por lado.
- Declaración del servicio de ubicación en Play Console y prueba cerrada (después de esta rama).
- Un ajuste en el perfil para forzar la fuente.

**Sería un fracaso aunque "funcione"**
- Que alguien con dispositivo vinculado grabe sin querer con el móvil porque se le olvidó conectarlo.
- Que el modo móvil marque casi 0° en curvas largas (el fallo del acelerómetro solo, punto P9).
- Que el modo dispositivo deje de funcionar igual que ahora (reconexión, recuperación de rutas, subida).
- Que los récords, mapas y gráficas dejen de funcionar como ahora.

## 3. Restricciones

- Android: Kotlin, Material 3 (skill `android-material3`), sin dependencias nuevas salvo que haga mucha falta.
- Grabación en segundo plano con el servicio en primer plano que ya existe; no se pide ubicación en segundo plano (la ruta empieza con la app abierta).
- Backend: Spring Boot con `ddl-auto=update`. Sin tablas nuevas (no hay que activar RLS en Supabase).
- Los tests del backend tienen que seguir pasando en GitHub Actions; el PR solo se fusiona en verde y con el OK de Jaime.
- El firmware actual ya manda la inclinación **con signo** (derecha = positivo, el lado del paso 2 de calibración) en los campos 4 y 5 de la trama; no se toca.

## 4. Enfoques considerados

1. **Interfaz `FuenteTelemetria` con dos implementaciones** (elegido): `ConexionBle` (lo actual) y una nueva `SensoresMovil` cumplen el mismo contrato; `GrabacionRuta`, `GrabacionService` y `TelemetriaFragment` hablan con "la fuente de esta ruta" y no con el Bluetooth. Cada pieza hace una cosa, una tercera fuente no toca la grabación y es la decisión de arquitectura que se defiende en el TFG (punto P3). Obliga a tocar un poco archivos que ya funcionan.
2. **Los sensores del móvil se hacen pasar por el dispositivo** (descartado): meter sus datos por el canal de `ConexionBle`. Casi no toca nada, pero los estados del Bluetooth y la reconexión no tienen sentido con el móvil y no se puede justificar en la defensa.
3. **Dos grabadoras separadas** (descartado): duplica guardar puntos, recuperar y subir.

Para la inclinación en el móvil se eligió **la fórmula del giróscopo** frente al vector de rotación de Android con calibración de 2 pasos: el vector de rotación también se corrige con la gravedad y en curvas largas acaba cerca de 0°, como el ESP32 actual.

## 5. Lo decidido

### 5.1 Qué fuente se usa (al pulsar Iniciar)

| Situación | Qué pasa |
|---|---|
| Sin ningún dispositivo vinculado a la cuenta | Se graba con el móvil, sin preguntar. |
| Dispositivo vinculado y conectado | Se graba con el dispositivo, sin preguntar. |
| Dispositivo vinculado pero sin conectar | **No** arranca sola. Diálogo "Tu dispositivo no está conectado" con **Conectar** y **Grabar con el móvil**. |

- Debajo del botón Iniciar se ve siempre con qué se va a medir: "📱 Se medirá con el móvil" / "🏍 Se medirá con tu dispositivo". Durante la ruta, "Se mide con…".
- Sigue visible el aviso para vincular un dispositivo cuando no hay ninguno ("¿Tienes un dispositivo Trackify? Vincúlalo"), sin bloquear Iniciar.
- Iniciar ya **no** queda deshabilitado sin dispositivo.
- Si el dispositivo se desconecta a mitad de ruta: igual que ahora (reconexión automática, la ruta no pasa al móvil).
- La fuente elegida se guarda con la ruta en curso (en disco), para que al recuperar la ruta tras cerrarse la app se siga con la misma fuente.
- Durante una ruta con el móvil no se busca ni se reconecta el dispositivo, aunque se encienda a mitad de ruta.

### 5.1 bis Moto de las rutas grabadas con el móvil

- **Toda ruta nueva tiene moto.** Con el dispositivo sale de su serie, como ahora.
- **Sin ninguna moto en "Mis motos"**, al pulsar Iniciar (con el móvil) sale el aviso "Antes de tu primera ruta, dinos qué moto llevas" y abre el formulario de moto que ya existe (`MotoFormActivity`, solo marca y modelo obligatorios). Al guardarla se vuelve a Telemetría y ya se puede iniciar. Si se cancela, no se inicia.
- Con el móvil y **una sola moto**: no hay campo, la ruta va a esa moto.
- Con el móvil y **varias motos**: el diálogo "Guardar ruta" muestra un campo **Moto** (entre el nombre y las notas), con la última usada con el móvil ya elegida (guardada en el móvil; si no hay ninguna anterior, la primera de la lista). Se puede cambiar antes de guardar. No hay opción "Sin moto".
- Se manda como `motoId` (ya existe en `NuevaRutaDTO`).
- Si luego se borra una moto, sus rutas se quedan sin moto, como ahora (no se cambia).

### 5.2 Inclinación en el modo móvil

- Fórmula: **tumbada = asin(v · ω' / g)**, con `v` la velocidad del GPS en m/s, `ω'` la velocidad de giro medida por el giróscopo **proyectada sobre la gravedad aparente** que ve el móvil (en rad/s) y `g = 9,81 m/s²`. El cociente se limita a [−1, 1] antes del `asin`.
- Por qué `asin` y no `atan`: en una curva estable la gravedad aparente va inclinada con la moto, así que la proyección vale `ω · cos(tumbada)`; con `tan(tumbada) = v·ω/g` queda `sin(tumbada) = v·ω'/g`. Con `atan(v·ω'/g)` una tumbada de 45° saldría unos 35°.
- La proyección hace que no importe cómo esté colocado el móvil y da el **lado** con su signo. Convención igual que el ESP32: **derecha = positivo**.
- **Sin calibración**: en el modo móvil no hay botón de calibrar. El único ajuste, el error del giróscopo en reposo (punto P11), se mide solo cuando la moto está parada y se resta.
- Se filtra el ruido (vibración del manillar, movimiento del cuerpo si va en el bolsillo). El aviso al empezar con el móvil: "Para más precisión, sujeta el móvil al manillar"; el bolsillo se permite.
- Si el móvil no tiene giróscopo, se graba igual sin inclinación y se avisa una vez (decisión mía, ver §7).

### 5.3 Frecuencias

| Qué | Cada cuánto |
|---|---|
| Lectura del giróscopo del móvil | ~20 ms (unas 50 veces por segundo), siempre; gasta muy poco frente al GPS y la pantalla |
| GPS del móvil | 1 vez por segundo (lo normal del GPS) |
| Dibujo de la aguja | a la velocidad de la pantalla, con animación suave hacia el último valor |
| Punto guardado de la ruta | cada 2 s con el pico de esos 2 s, como ahora |
| Trama del dispositivo | cada 200 ms, como ahora (no se toca el firmware) |

La animación suave también hace falta en el modo móvil, porque la velocidad del GPS cambia de golpe una vez por segundo.

### 5.4 Medidor de aguja en Telemetría

- Sustituye al número de inclinación como dato principal de la pantalla, en los dos modos.
- Estilo de la "cabina" de la landing (`landing.html`), **sin la moto**: arco simétrico de −60° (izquierda) a +60° (derecha) con 0° arriba, aguja desde el centro, número grande de grados debajo y "Izquierda" / "Recto" / "Derecha".
- Color de la aguja y del número que cambia **poco a poco**: verde (0°) → amarillo (~22°) → naranja (~38°) → rojo (~52° o más), con los mismos colores que la web (`#4ADE80`, `#FACC15`, `#FB923C`, `#F87171`). El arco lleva el degradado fijo de la web.
- Maqueta aprobada: opción A de `.superpowers/brainstorm/…/content/medidor-inclinacion.html`.

### 5.5 Lado de la tumbada

- La pantalla usa el valor **con signo** (para que la aguja vaya a un lado u otro).
- Los **puntos** de la ruta se siguen guardando **sin signo**, como ahora: `inclinacionMaxima`, el récord, los colores del mapa y la gráfica no cambian.
- Nuevo: **máximo a la izquierda** y **máximo a la derecha** de cada ruta, que `GrabacionRuta` lleva mirando **cada lectura** (no solo el punto de cada 2 s), para no perder ninguno de los dos lados en una "S" rápida.
- Se muestran en el detalle de la ruta (app y web: "Izquierda 41° · Derecha 35°") y como dos récords en el perfil y las estadísticas (app y web).

### 5.6 Backend

- `Ruta` gana `origen` (enum `DISPOSITIVO` / `MOVIL`), `inclinacionMaxIzquierda` e `inclinacionMaxDerecha` (obligatorios; 0 si no hubo curvas a ese lado). `NuevaRutaDTO` los recibe.
- `inclinacionMaxima` se queda como está.
- **Rutas antiguas: se borran todas** (todas son de prueba). El código no contempla rutas sin `origen` ni sin izquierda/derecha: `origen` es obligatorio en la API (400 si falta) y en la columna. Hay que borrar las rutas (con sus puntos y fotos) **antes de arrancar por primera vez el backend nuevo** contra Supabase (el servidor local usa la misma BD), porque `ddl-auto=update` no puede añadir una columna obligatoria a una tabla con filas. Claude pide confirmación justo antes de borrarlas.
- `Estadisticas` suma los récords de izquierda y derecha.
- Historial (app y web): icono que distingue las rutas del móvil de las del dispositivo.

### 5.7 Permisos y servicio en Android

- La ubicación precisa se pide **al pulsar Iniciar con el móvil** (no al abrir la app), junto con las notificaciones como ahora. Si se deniega, no arranca y se explica por qué. Si la ubicación del sistema está apagada, aviso con botón para activarla (como ya hace el Bluetooth en Android 11).
- El permiso de ubicación deja de estar limitado a Android 11 o inferior en el manifest (ahora tiene `maxSdkVersion="30"`); el escaneo BLE sigue sin usarla en Android 12+ (`neverForLocation`).
- El servicio en primer plano se declara como `connectedDevice|location` y arranca con el tipo de la fuente de la ruta: `location` con el móvil, `connectedDevice` con el dispositivo (si no, Android 14 lo rechaza sin permiso de Bluetooth). Permiso `FOREGROUND_SERVICE_LOCATION` nuevo.
- La notificación muestra el estado de la fuente (con el móvil, p. ej. "Esperando señal GPS…" hasta tener posición).
- **Solo ubicación "mientras se usa la app"**, nunca "todo el tiempo" (`ACCESS_BACKGROUND_LOCATION`): el servicio en primer plano arrancado con la app abierta sigue recibiendo el GPS con la pantalla apagada o en otra app. Pedir "todo el tiempo" obliga a mandar al usuario a Ajustes, Android lo recuerda periódicamente y Google lo rechaza cuando basta con un servicio en primer plano.
- Si Android mata el proceso a mitad de una ruta con el móvil y relanza el servicio (`START_STICKY`) en segundo plano, no podrá arrancar como `location`: en ese caso el servicio se para sin fallar y deja una **notificación normal** "La grabación se ha parado. Abre Trackify para seguir". La ruta sigue en disco como grabando; al abrir la app continúa con la lógica actual (si pasaron menos de 30 min sigue grabando, si no queda pendiente). Lo grabado antes del corte no se pierde.
- La pantalla de calibración es solo para el dispositivo.

### 5.8 Pruebas

- Android, unitarias: la fórmula de la tumbada (incluido el signo y velocidad baja), los máximos de izquierda y derecha, que `desdeTrama` conserve el signo y que el punto guardado siga sin signo.
- Backend: la API guarda y devuelve `origen` e izquierda/derecha; las rutas sin esos datos siguen funcionando; estadísticas con y sin datos de lado.
- Manual en el móvil: los tres casos de la tabla de §5.1, sin motos (aviso y formulario), con una y con varias (campo Moto), recuperar una ruta del móvil tras cerrar la app (aviso de "se ha parado" y que sigue al abrir), y grabar con la pantalla apagada.
- En moto (después de la rama, ya en el traspaso): los dos modos a la vez y el móvil en el manillar frente al bolsillo.

## 6. Lo que queda para quien lo construya

- La forma exacta de la interfaz `FuenteTelemetria` (métodos, estados de cada fuente) y dónde vive la data class `Telemetria` (hoy dentro de `ConexionBle`).
- El filtro del giróscopo, el umbral de velocidad por debajo del cual la tumbada es 0 y cómo detectar "parado" para medir el error del giróscopo.
- Cómo se dibuja el medidor (vista propia con `Canvas` u otra cosa) y la animación suave, siguiendo `android-material3`.
- Cómo se reparte la pantalla de Telemetría alrededor del medidor.
- El orden de los commits dentro de la rama.

## 7. Decisiones mías (para revisar)

- GPS con `LocationManager` del sistema (proveedor GPS, 1 s), sin añadir Google Play Services Location.
- Sin giróscopo: grabar sin inclinación y avisar, en vez de no dejar grabar.
- Escala del medidor ±60° y umbrales de color 22° / 38° / 52°, como en la maqueta.
- La fórmula corregida a `asin` (§5.2), tras la revisión.
- Moto por defecto con varias motos: la última usada con el móvil, o la primera si no hay ninguna anterior.
