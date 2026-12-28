# Aspecto: estilo "A + B"

Elegido por Jaime el 20/12/2026: la limpieza de A, con su lista de rutas, y el detalle con mapa de B. Maquetas:
<https://claude.ai/artifact/23UVz7FDimLeEmQqRmGPva> (filas "A + B", en claro y oscuro). El 22/12/2026 se añadieron el azul
y las tarjetas; maquetas, en las dos primeras filas de <https://claude.ai/artifact/XybQodjQnLTKepbCehjiaS>.

**La idea:** fondo blanco o negro, tarjetas suaves y dos colores con trabajo propio: el **azul** dice qué se toca o está
elegido, y los de **inclinación**, cuánto se tumba. Lo que identifica a Trackify es la
**trazada coloreada**: sale en Rutas, en el detalle y al guardar.

## Color

| Uso | Claro | Oscuro |
|---|---|---|
| Fondo | `#FFFFFF` | `#0C0D0E` |
| Tarjetas, buscador y chips | `#F3F3F3` | `#1D2022` |
| Lo que lleva fondo dentro de una tarjeta (selector, minimapa, botón) | `#E4E4E4` | `#2D3134` |
| Barra de pestañas | `#FFFFFF` con sombra | `#2A2D30` |
| Texto e iconos | `#111111` | `#F5F5F3` |
| Texto secundario | `#555555` | `#A5A8AB` |
| Líneas finas | `#D4D4D4` | `#33373A` |
| **Azul** del logo: botón principal, interruptor, líneas, barra elegida | `#007896` | `#00CFFF` |
| Texto sobre el azul | `#FFFFFF` | `#0B1229` |
| Fondo de lo elegido (selector, chip, pestaña) | `#D5F4FD` | `#18404A` |
| Texto, enlaces e iconos en azul | `#006C87` | `#00CFFF` |
| Grabando, errores y borrar | `#C81E1E` | `#F87171` |

El azul es el cian del logo. En claro va oscurecido (mismo tono) porque el vivo no se lee sobre blanco (1,8:1). Todas las
parejas de texto y fondo de la tabla pasan de 4,5:1, también sobre tarjeta; sobre el fondo de lo elegido, en claro, va
`#006C87`, no `#007896`. Si se cambia un color, se vuelve a medir en los dos modos.

Inclinación (los `tumbada_*`; los tramos no cambian): menos de 15°, 15–30°, 30–40° y más de 40°.

- El color de inclinación solo se usa para inclinación. Ni la velocidad va en verde ni el tiempo en azul.
- El azul es solo para lo que se toca o está elegido: botón principal, pestaña y opción elegidas, interruptores encendidos,
  el campo donde se escribe, progreso, enlaces, y el punto y el tramo elegidos en mapa y gráfica. También las barras de km
  de Datos y los iconos de sus tres totales. Nunca en títulos ni números.
- Siguen en blanco, negro y gris: botones secundarios, botones redondos sobre mapa o foto, flechas de navegación, la línea
  de velocidad y **"Finalizar ruta"**: en marcha el único color, aparte del punto rojo, es la inclinación.
- Nunca depender solo del color: el número o el lado van siempre al lado.

## Letra

**Figtree** (Google Fonts, licencia OFL), en lugar de Space Grotesk y Roboto. Una sola familia. En la app,
`@font/figtree` para todo y `@font/figtree_grande` (800) para títulos y números grandes; nunca poner otra fuente.
En Android 8 los grosores salen de archivos sueltos (`font/`); desde Android 9, del variable (`font-v28/`): si se toca uno, tocar los dos.

| Uso | Tamaño | Peso |
|---|---|---|
| Inclinación en marcha | 120sp | 800 |
| Velocidad en marcha | 84sp | 800 |
| Título de pestaña | 32sp | 800 |
| Nombre de ruta en el detalle | 26sp | 800 |
| Dato | 24–26sp, con la unidad a la mitad | 700 |
| Título de sección fuera de una tarjeta ("Mis motos") | 20sp | 700 |
| Título dentro de una tarjeta, nombre en lista | 17sp | 700 |
| Título de grupo en Ajustes, encima de su tarjeta | 14sp, gris | 500 |
| Texto | 16sp | 400 |
| Etiqueta de dato, secundario | 13–14sp | 400–500 |

- La etiqueta, pequeña y gris, encima del dato. Sin mayúsculas espaciadas.
- Nada por debajo de 12sp.

## Espacio y forma

- Margen lateral de 24dp en títulos y textos sueltos; las tarjetas, a 16dp del borde y con 16dp por dentro (12dp si
  empiezan por una imagen). Entre tarjetas, 10–12dp; entre secciones, 22–32dp.
- **Una tarjeta por cosa** (en Datos, también cada uno de los tres totales): una ruta, una moto, un grupo de ajustes, los datos, la gráfica. Relleno suave, esquinas de 20dp,
  sin borde ni sombra.
- Las tarjetas de una misma lista miden lo mismo: lo que unas tienen y otras no (las fotos) va en un hueco lateral, no debajo.
- **Nunca una tarjeta dentro de otra.** Lo que va dentro con fondo usa el gris un paso más marcado.
- **Sin tarjetas:** Grabar y en marcha (se miran de un vistazo), y los formularios, el login y la bienvenida (los campos ya
  son bloques).
- Sigue prohibido el patrón antiguo: tarjeta gris azulada con borde de 1dp.
- Esquinas: botón principal y barra, redondos del todo; mapas y fotos, 20dp; miniaturas y chips, 12–16dp; hojas
  inferiores, 24dp arriba.
- Sombra solo en lo que flota: barra de pestañas y botones sobre el mapa. La de la barra va en `@dimen/barra_sombra` (menor en Android 8, que la
  pinta mucho más oscura).

## Piezas

- **Botón principal:** 60dp de alto, a lo ancho, redondo, azul, 17sp. "Finalizar ruta" igual pero negro (blanco en
  oscuro): el rojo queda para borrar.
- **Los botones no cambian** de sitio, texto ni color según lo que se elija en la pantalla.
- **Botón secundario:** 52dp, relleno gris o solo texto. En «Compartir imagen», 60dp como el principal: valen lo mismo. Desactivado, gris y con el motivo escrito.
- **Selector de dos opciones:** la elegida, con fondo azul suave y texto azul; la otra, en gris y siempre pulsable. Una opción
  que no se puede usar se deja elegir y se explica; apagada parecía simplemente "no elegida".
- **Interruptor:** encendido, azul; apagado, solo contorno del color del texto, para que no parezca bloqueado.
- **Barra de pestañas:** flotante, a 20dp de los bordes, 68dp de alto; la activa con fondo azul suave, icono y texto azules.
  Las listas dejan hueco debajo para no quedar tapadas.
- **Barra de arriba sobre un mapa o foto:** botones redondos flotantes; al bajar, coge fondo y título (`BarraFlotante`).
- **Chips y buscador:** 44–52dp, relleno suave y sin borde.
- **Iconos:** de línea, 24dp, trazo de 1,8 y puntas redondas, todos de la misma familia. La moto es para motos y el chip
  para el dispositivo.
- **Botón de solo icono:** 48dp con el icono de 24dp centrado, es decir, 12dp de margen por lado. El de Material trae 8dp y lo
  deja descentrado: se usa siempre el estilo propio. El botón de filtros solo reserva hueco para el número si hay filtros.
- **Rejilla de datos:** 2 o 3 columnas en una sola tarjeta; una tarjeta por dato solo en los tres totales de Datos.

## Mapas

- Fondo claro y apagado para que mande la trazada; en oscuro, mapa oscuro.
- Trazada de 5–7dp con borde blanco (o del color del fondo en oscuro), coloreada por inclinación. Salida con círculo
  hueco y llegada con círculo relleno.
- A sangre en el detalle; con esquinas de 20dp en Guardar ruta.
- Donde no hubo GPS, o hay un salto imposible, la trazada se corta: no se une con una recta ni suma kilómetros.
- **Minimapa de la lista:** cuadrado de 78dp con el gris de dentro de tarjeta, esquinas de 14dp y solo la trazada, de 3,5dp. Sin mapa de
  fondo: se lee mejor en pequeño y no hay que cargar un mapa por fila.
- **Imagen para compartir** (`ImagenRuta`, `imagen_ruta.xml`): 1080 × 1350, siempre en oscuro y con la misma letra, sea cual sea el móvil.
  Nombre, fecha, trazada de 5dp sin mapa y cuatro datos.
- **Imagen sin fondo** (`imagen_ruta_sin_fondo.xml`), la que sale elegida: para ponerla encima de una foto propia, como en Strava. Datos centrados
  en blanco con sombra, trazada de 7dp con borde oscuro y "Trackify" debajo; el alto se ajusta a la forma de la ruta. La vista previa va sobre
  cuadros oscuros en los dos modos, porque las letras son blancas.
- **Trazada del login** (`TrazadaView.pintarDeAdorno`): es de adorno, no una ruta real. De 9dp y con los colores en degradado, verde
  en lo recto y rojo en la curva cerrada; los tonos vivos también en claro. En minimapas y mapas el color es un dato y va por tramos.
- Fondo de OpenFreeMap con estilo propio, claro y oscuro, el mismo en la app y en la web. Colores, grosores y nombres se cambian en
  `herramientas/generar-estilo-mapa.py`, nunca en los JSON que genera. Todo en grises, con el verde y el agua muy apagados: el color es de
  la trazada. Números de carretera (A-4132) siempre en horizontal. La atribución se queda visible.

## Gráficas

La de una ruta (las 40 barras de antes no se entendían):

- **Línea con ejes:** kilómetros abajo; a la izquierda, unas pocas líneas finas, **cada número con su unidad** (°, km/h, km). Una cosa cada vez, con el
  selector Inclinación / Velocidad encima; nunca dos escalas en la misma gráfica.
- Inclinación: "Izquierda" arriba y "Derecha" abajo, escritas, con línea de cero y los colores de inclinación. La ruta avanza
  hacia la derecha de la pantalla, así que la izquierda del piloto queda arriba (decidido por Jaime el 24/12/2026).
- Velocidad: línea negra (blanca en oscuro) con relleno gris suave.
- Al pasar un dedo: línea y punto azules, el valor en grande encima con su kilómetro, y el mismo punto en el mapa.
- **Ampliar:** barra inferior con la ruta entera y dos tiradores azules. Dos dedos y doble toque quedan como atajo. Una línea
  de ayuda dice las dos cosas.
- En rutas largas cada píxel guarda el máximo de su tramo, para no perder curvas. Sin GPS, la línea se corta.
- Las rutas antiguas no guardan el lado: salen solo hacia arriba; no se inventa.

En las barras de km de Datos, los meses van con su nombre ("Ene", "Feb"), no con la inicial; si no caben, uno de cada dos.

## Movimiento

- Corto y con motivo: la aguja y el paso de antes de salir a en marcha.
- **Barra de pestañas:** el fondo azul suave se desliza hasta la pestaña elegida, y la pantalla entra desde ese lado.
- **Cascada:** al entrar en Rutas, Datos o Perfil, las tarjetas aparecen subiendo, una detrás de otra. Las barras de km crecen.
- **Ondas de búsqueda:** en los pop ups de ubicación y dispositivo salen ondas azules del icono, como un radar (`OndasView`). Se
  paran si falla. Al guardar no hay: no se busca nada.
- Todo por debajo de medio segundo, salvo lo que indica que algo sigue en marcha.
- Nada que se mueva en marcha salvo los datos, el punto de "Grabando" y los puntos de "Reconectando…". Respetar "quitar animaciones" de Android.

## Se nota hecho con plantilla si…

Hay una tarjeta por dato, o tarjetas dentro de tarjetas · cada dato tiene un color porque sí · etiquetas en MAYÚSCULAS espaciadas · un icono delante
de cada título · degradados o brillos (salvo la trazada del login) · la pantalla serviría igual para una app de finanzas.
