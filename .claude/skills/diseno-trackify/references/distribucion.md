# Distribución: dónde va cada cosa

Se decide por lo que está haciendo el motero, no por el hueco que quede libre.

## 1. Las situaciones

| Situación | Cómo está | Qué necesita | Consecuencia |
|---|---|---|---|
| Antes de salir | De pie, con prisa, quizá con guantes | Empezar | Un botón grande abajo; lo demás, ya elegido de la última vez |
| En marcha | Mira un instante y no toca | Inclinación y velocidad | Dos datos enormes, sin navegación ni decisiones |
| En una parada | Baja de la moto, guarda el móvil | Saber que no se pierde nada | Estado "en pausa" claro; sigue sola, sin pedirle nada |
| Al terminar | Cansado, quiere irse | Guardar sin pensar | Nombre ya puesto, lo demás opcional |
| En casa | Sentado, con tiempo | Revivir la ruta | Mapa, datos, gráfica y fotos, con detalle |
| Mantenimiento | De vez en cuando | Encontrarlo | Todo en Perfil y Ajustes, con nombres claros |

En marcha se diseña para **miradas de menos de 2 segundos** (límite por mirada de las guías de distracción de la
NHTSA para coches; en moto, como poco, igual de estricto). Nada que haya que leer, buscar o confirmar.

## 2. Qué va en cada sitio

El sitio de todo lo que ya existe está en [mapa.md](./mapa.md). Para algo nuevo, responde en orden y quédate con el primer
"sí"; luego, la zona dentro de la pantalla sale del apartado 3.

**Acciones y opciones**
1. ¿Se usa en cada salida? → **Grabar**.
2. ¿Se hace con una ruta concreta (editar, compartir)? → el **detalle de esa ruta**.
3. ¿Se hace con varias rutas (buscar, filtrar, borrar varias)? → **Rutas**.
4. ¿Se hace con una moto o su dispositivo? → la **pantalla de esa moto**.
5. ¿Dice quién eres (foto, nombre, país, descripción)? → **Perfil**.
6. ¿Cambia cómo se comporta la app, y se toca de vez en cuando? → **Ajustes**.
7. ¿Es de la cuenta (contraseña, cerrar sesión, eliminar)? → **Ajustes › Cuenta**.
8. ¿Es información de la app (versión, privacidad, ayuda)? → **Ajustes › Acerca de**.

En corto: **Perfil es lo que eres y lo que tienes; Ajustes es cómo quieres que funcione la app.** Si algo se toca a menudo,
no es un ajuste: va junto a lo que afecta. Y si el sistema ya lo resuelve, no se repite.

Si ninguna da un "sí", o dos sitios parecen igual de buenos, no se coloca en el hueco que quede: se mira cómo lo hace una
app real, se le propone al usuario un sitio con el motivo y, cuando lo apruebe, se añade la regla aquí y la fila al mapa.

**Datos**
1. ¿Cambia mientras conduces y sirve de un vistazo? → **En marcha**.
2. ¿Habla de una sola salida? → **Detalle de ruta**.
3. ¿Sirve para reconocer una ruta entre otras? → **lista de Rutas**, y solo eso.
4. ¿Suma o compara varias salidas? → **Datos**.
5. ¿Es lo mismo, pero de una moto? → la **pantalla de esa moto**.

| Dato | En marcha | Lista | Detalle | Datos | Moto |
|---|---|---|---|---|---|
| Inclinación y velocidad del momento | Sí | | | | |
| Distancia | Sí | Sí | Sí | Total, media por ruta y récord | Total |
| Tiempo en marcha | Sí | Sí | Sí, y el total si hubo paradas | Total y récord | Total |
| Máxima de inclinación | Cada lado | La mayor | Cada lado | Récord de cada lado | Récord de cada lado |
| Velocidad máxima | | | Sí | Récord | Récord |
| Velocidad media | | | Sí | | |
| Gráfica de la ruta, fotos, descripción | | Una foto | Sí | | |
| Número de rutas y evolución de km | | | | Sí | Número |

Perfil no lleva estadísticas: ya tienen su pestaña. Si un dato parece encajar en dos sitios, va completo en uno y, como
mucho, resumido en el otro.

## 3. Reglas de colocación

**Acciones**
- Un solo botón principal por pantalla, a lo ancho y abajo, al alcance del pulgar. Fijo: no se va al hacer scroll.
- Editar, eliminar y compartir algo: menú ⋯ arriba a la derecha de ese algo. Como mucho un icono suelto a su lado.
- Añadir: junto a lo que se añade ("Añadir fotos" en la sección Fotos).
- Una acción sobre un dato va pegada a ese dato. Nunca un botón suelto entre dos bloques.
- Lo que no se puede usar se ve desactivado y dice por qué al lado ("Vincula un dispositivo en Mis motos").
- Lo que pierde datos pide confirmación, en rojo y con el verbo exacto ("Descartar ruta"). Con tres opciones: la
  principal rellena, la neutra sin relleno y la destructiva en rojo.
- Finalizar no borra nada: lleva a guardar, y desde ahí se puede seguir grabando.

**Contenido**
- De arriba abajo: qué es → lo importante → el detalle → lo opcional.
- Datos del mismo rango, mismo tamaño y en la misma rejilla (2 o 3 columnas). Ninguno descolgado debajo en pequeño.
- Izquierda y derecha siempre en su lado de la pantalla, nunca al revés ni una encima de otra.
- Un dato por línea o celda; nada de frases con puntos (•) entre datos, salvo fecha y moto bajo un título.
- El mismo dato no sale dos veces en la pantalla, ni el mismo icono con dos significados.
- Una sección vacía dice qué saldrá ahí y cómo llenarla, o no sale.

**Navegación**
- Cuatro pestañas fijas: **Grabar, Rutas, Datos, Perfil**. Android recomienda de 3 a 5 y del mismo nivel: Ajustes y
  Mis motos no son pestañas.
- La barra desaparece al grabar, en los detalles y en los formularios.
- Detalle: flecha atrás arriba a la izquierda. Formulario: ✕ a la izquierda y "Guardar" como botón principal abajo.
- Salir de un formulario con cambios pregunta antes.

**Ventanas**
- Filtros y elecciones cortas: hoja inferior. Confirmaciones: diálogo. Más de dos campos: pantalla completa.
- Avisos de algo que ya ha pasado: snackbar. Estados que duran (grabando, sin señal): fijos en pantalla.

**Textos**
- Botones con verbo y objeto: "Guardar ruta", no "Aceptar".
- Un concepto, un nombre en toda la app: "descripción" (no "notas"), "inclinación", "en marcha", "dispositivo".
- Sin jerga: ni ESP32, ni C1/C2, ni BLE. Un ajuste se llama por lo que consigue, con una línea de ayuda.
- Unidad siempre junto al número.

## 4. Pantallas

### Grabar, antes de salir
1. Estado en una línea: listo, buscando GPS o dispositivo sin conectar.
2. Medidor a cero (enseña lo que va a medir).
3. Selector Móvil / Dispositivo, con lo último usado.
4. Botón: "Iniciar ruta", o "Conectar dispositivo" si hace falta.

No va aquí: calibrar, motos, ajustes ni estadísticas. Iniciar ruta nunca pide añadir una moto: eso va en la bienvenida.

### Grabar, en marcha
1. Arriba: punto rojo "Grabando" y tiempo.
2. Centro: inclinación enorme, con arco y lado.
3. Debajo: velocidad (el segundo dato más grande), distancia y máximas de cada lado.
4. Abajo: "Finalizar ruta", solo.

En una parada, la línea de estado pasa a "Ruta en pausa" y dice qué no hay que apagar. El mapa en directo queda
fuera por ahora: gasta batería y compite con la inclinación.

### Guardar ruta
1. Resumen: trazada, distancia, tiempo en marcha y máximas.
2. Nombre (ya propuesto), moto (la última usada), descripción y fotos, opcionales.
3. Abajo: "Guardar ruta". Arriba a la izquierda, "Seguir grabando". "Descartar ruta", en rojo y al final.

### Rutas
1. Buscador y un botón de filtros con el número de filtros puestos (hoja inferior: fechas, moto, grabada con, orden).
2. Lista en filas, la más reciente primero. A la izquierda, el minimapa: la trazada coloreada sobre un cuadrado liso. En
   medio, nombre, fecha y una línea con distancia, tiempo y máxima. A la derecha, si hay fotos, una pequeña y cuántas más.
3. Tocar en cualquier parte abre el detalle.

Caben unas cinco por pantalla. Elegido por Jaime frente al mapa a lo ancho.

### Detalle de ruta
1. Mapa a sangre con la trazada coloreada; flecha atrás y ⋯ encima. Tocar el mapa lo amplía.
2. Nombre, fecha y moto.
3. Seis datos en 3 × 2: distancia, en marcha, velocidad máxima / máxima izquierda, máxima derecha, media.
4. Gráfica de inclinación o velocidad, en barras; al arrastrar, el punto se mueve en el mapa y con dos dedos se amplía.
5. Fotos. 6. Descripción, si la hay.

### Datos
1. Periodo: Todo, Año, Mes.
2. Kilómetros en grande y su gráfica.
3. Totales en rejilla.
4. Récords, con las dos inclinaciones una a cada lado; cada récord abre su ruta.

### Perfil
1. Foto, nombre, país y descripción, si la hay. Lápiz para editar y rueda de Ajustes, arriba a la derecha.
2. Mis motos, en filas con su foto y si llevan dispositivo. "Añadir moto" al final de la lista.

### Moto
1. Foto, nombre y ficha con un dato por línea.
2. Sus números: rutas, distancia, en marcha, velocidad máxima y récord de cada lado.
3. Dispositivo: estado, **calibrar** y desvincular, o "Vincular dispositivo" si no tiene. Calibrar va aquí, y no en
   Ajustes, porque es de ese aparato y de esa moto.

⋯ para editar y eliminar la moto.

### Ajustes
Una lista sin cajas, con su estado a la vista:
1. Apariencia: modo oscuro.
2. Grabación: no apagar la pantalla durante la ruta; permisos y batería.
3. Trackify: Cuenta y Acerca de, cada una en su pantalla. Cuenta: correo, cambiar contraseña, cerrar sesión y, al final y en rojo,
   eliminar cuenta. Acerca de: versión y privacidad.

Interruptor en lo de sí o no; flecha en lo que abre otra pantalla.

### Login, registro y bienvenida
Una cosa por pantalla en la bienvenida (nombre, moto, foto, país y descripción; se puede dejar en blanco), con progreso
arriba y "Continuar" fijo abajo. En el login: logo, correo,
contraseña, botón principal y Google debajo.

## 5. De dónde sale

- **Strava, grabar:** "Start" abajo, los ajustes en una hoja inferior y "Finish" lleva a la pantalla de guardar.
  <https://support.strava.com/en-us/articles/15402137-recording-an-activity>
- **Strava, detalle:** mapa, fotos y datos en una sola página, con un resumen siempre visible.
  <https://support.strava.com/en-us/articles/15401886-ride-activity-pages>
- **Calimoto:** al terminar sale el resumen y ahí se pone nombre y se guarda. Pausar está en un menú; Trackify lo hace solo.
  <https://support.calimoto.com/hc/en-us/articles/8235400613532-How-Do-I-Record-a-Ride>
- **Android, navegación:** <https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns>
- **Android, ajustes:** solo preferencias que se tocan poco; lo frecuente, junto a lo que afecta; Ajustes no es una
  pestaña; cuenta e información de la app, en pantallas aparte.
  <https://developer.android.com/design/ui/mobile/guides/patterns/settings>
- **NHTSA, distracción:** <https://www.nhtsa.gov/sites/nhtsa.gov/files/811820.pdf>
- **Uso real de Jaime:** sus quejas sobre la app (datos descolgados, iconos repetidos, "notas" y "descripción", ajustes
  que no se entienden) son las reglas de contenido y textos de arriba.

La tabla de datos y lo que no tiene fuente aquí es criterio propio. Si hay que resolver algo nuevo, mira primero cómo lo hace una app real
y añade el enlace.
