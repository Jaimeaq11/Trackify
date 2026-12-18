# Guía de patrones UX de Trackify

Complementa a [trackify-m3-catalog.md](./trackify-m3-catalog.md): el catálogo dice **cómo se ve** cada cosa; esta guía dice **dónde va y cómo se comporta**, siguiendo cómo lo resuelven apps profesionales reales (Strava, Calimoto, Garmin Connect, Google Fit, Ajustes de Android) y las guías oficiales de Material Design 3.

Regla de oro: si no sabes dónde colocar algo, piensa en cómo lo hace Strava o una app de Google y haz lo mismo. Nunca inventes una ubicación "porque cabe".

---

## 1. Reglas generales

### Jerarquía de acciones
- **Una sola acción principal por pantalla.** Botón Filled, grande, en la zona inferior (alcance del pulgar). En Telemetría: "Iniciar ruta" / "Finalizar ruta".
- **Acciones secundarias de la pantalla** → iconos en la `MaterialToolbar` (máx. 2) y el resto en el menú de desbordamiento (⋮).
- **Nunca** botones de acción sueltos en mitad del contenido (p. ej. "Editar perfil" entre dos tarjetas de datos).
- **Configuración y mantenimiento** (calibración C1/C2, cuenta, cerrar sesión) → pantalla de **Ajustes**, nunca en la pantalla principal.
- Un botón que no se puede usar se muestra **deshabilitado con el motivo visible** (texto de apoyo: "Conecta el dispositivo para empezar"), no oculto ni fallando en silencio.

### Navegación
- `BottomNavigationView` solo para los 3 destinos de nivel superior (Telemetría, Historial, Perfil). No se añaden más pestañas.
- Patrón **lista → detalle**: la tarjeta de la lista es un resumen (3–4 datos); tocarla abre una pantalla de detalle con flecha atrás en la toolbar.
- Las pantallas secundarias (detalle, editar perfil, ajustes, calibración) **ocultan la barra inferior** y tienen flecha atrás (o ✕ si es un formulario).
- El botón atrás del sistema siempre hace lo esperado: vuelve a la pantalla anterior. Si hay cambios sin guardar, pregunta "¿Descartar cambios?".

### Formularios y edición
- Edición con varios campos (editar perfil, editar ruta) → **pantalla completa**: ✕ a la izquierda de la toolbar, "Guardar" (TextButton) a la derecha.
- Diálogos (`MaterialAlertDialogBuilder`) solo para cosas cortas: confirmaciones, 1–2 campos (nombre de la ruta al finalizar).
- Validación **inline**: error debajo del campo con `TextInputLayout.error`, no en un Toast.
- El botón de enviar muestra estado de carga (deshabilitado + `CircularProgressIndicator`) para evitar dobles envíos.

### Acciones destructivas
- Eliminar algo → diálogo de confirmación con el botón destructivo en `colorError`, o eliminar + `Snackbar` con "Deshacer".
- Descartar una ruta grabada → confirmación siempre (se pierden datos que no se pueden recuperar).
- "Cerrar sesión" va **al final de Ajustes**, en color de error, con confirmación.

### Estados de cada pantalla con datos
Toda pantalla que carga datos del servidor define sus 4 estados:
1. **Cargando**: `LinearProgressIndicator` o skeleton; nunca pantalla en blanco.
2. **Vacío**: icono + texto explicativo + acción ("Aún no tienes rutas" → "Iniciar mi primera ruta").
3. **Error**: mensaje humano ("No se pudo conectar con el servidor") + botón "Reintentar".
4. **Contenido**.

### Feedback al usuario
- Resultado de una acción (ruta guardada, perfil actualizado, error de red) → `Snackbar`, no `Toast`.
- Errores de formulario → inline en el campo.
- Estado persistente (BLE conectado/desconectado, grabando) → chip o indicador fijo visible en la pantalla, no un mensaje que desaparece.
- **Nunca fallar en silencio**: toda llamada de red que falla muestra algo al usuario.

### Textos
- Botones con verbo de acción concreto: "Guardar ruta", "Conectar dispositivo", no "OK" / "Aceptar" cuando se puede ser específico.
- Sin jerga técnica de cara al usuario: "Dispositivo Trackify", no "ESP32"; "Calibrar sensor", no "C1/C2".
- Unidades siempre visibles (km, km/h, °) y formato consistente (`1:24:05`, `32,4 km`).

### Ergonomía (contexto moto)
- Métricas en vivo grandes y legibles de un vistazo; la información crítica arriba, las acciones abajo.
- Zonas táctiles de mínimo `48dp`; las acciones durante la ruta, más grandes aún (se usan con prisa o con guantes).
- Mantener la pantalla encendida mientras se graba una ruta.

---

## 2. Mapa de pantallas de Trackify

| Pantalla | Cómo se llega | Contenido (por importancia) | Acciones y su ubicación |
| :--- | :--- | :--- | :--- |
| **Telemetría** | Pestaña 1 | Tarjeta de estado del dispositivo, inclinación en vivo, velocidad y duración | Principal abajo: un solo botón Iniciar ↔ Finalizar ruta (Iniciar deshabilitado sin dispositivo, con texto de ayuda). "Conectar dispositivo" dentro de la tarjeta de estado; se oculta al conectar |
| **Guardar ruta** | Al finalizar una ruta | Nombre (obligatorio), descripción, resumen de la ruta | Diálogo o bottom sheet: "Guardar" (principal), "Descartar" (con confirmación) |
| **Historial** | Pestaña 2 | Lista de tarjetas: nombre, fecha, km, inclinación máx. | Tocar tarjeta → Detalle. Estados vacío/carga/error |
| **Detalle de ruta** | Tocar tarjeta del historial | Mapa de la trazada, métricas completas, descripción | Toolbar: flecha atrás; ⋮ → Editar, Eliminar (con confirmación) |
| **Perfil** | Pestaña 3 | Avatar + nombre, correo, país, "Sobre mí", estadísticas y Mis motos | Toolbar: ✏️ Editar perfil (también al tocar el avatar) y ⚙️ Ajustes |
| **Editar perfil** | ✏️ en Perfil | Foto, nombre, email | Pantalla completa: ✕ cerrar, "Guardar" en toolbar |
| **Ajustes** | ⚙️ en Perfil | Apariencia (modo oscuro), Grabación, Dispositivo (Calibrar sensor), Cuenta, Acerca de y Zona peligrosa | Filas de lista clicables de `48dp`+ con chevron; las de sí/no, con interruptor |
| **Calibración** | Ajustes → Dispositivo → Calibrar sensor | Flujo guiado de 2 pasos con instrucciones e ilustración ("Pon la moto recta" → "Inclínala a la derecha") | Botón principal por paso: "Calibrar"; progreso visible |
| **Login / Registro** | Inicio sin sesión | Logo, campos, enlace a la otra pantalla | Principal: "Iniciar sesión" / "Crear cuenta". Errores inline. Tras registrarse entra directo a la app |

---

## 3. Proceso obligatorio antes de implementar una pantalla

Antes de escribir XML o Kotlin para una pantalla nueva o un rediseño, presenta al usuario un **mini-brief** y espera su visto bueno:

1. **Cómo se llega**: desde qué pantalla y con qué elemento.
2. **Contenido**: qué muestra, ordenado por importancia.
3. **Acciones**: cuál es la principal y dónde va cada acción secundaria (según §1).
4. **Estados**: cargando / vacío / error / contenido (si aplica).
5. **Referencia real**: qué app profesional lo resuelve así (p. ej. "como el detalle de actividad de Strava").

Si el usuario quiere verlo antes, se puede maquetar primero en Figma.

Si una petición del usuario choca con esta guía (p. ej. poner un botón de configuración en Telemetría), avísalo y propón la alternativa profesional antes de implementarla.
