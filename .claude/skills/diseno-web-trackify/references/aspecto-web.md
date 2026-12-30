# Aspecto de la web

**Se parte de [`aspecto.md` de la app](../../diseno-trackify/references/aspecto.md)**: paleta clara y oscura, Figtree, colores
de inclinación, tarjetas, botones, esquinas, mapas y gráficas. Aquí solo va lo que cambia por ser web o por ser la
landing. Si algo no está aquí, vale lo de la app. Maquetas: <https://claude.ai/artifact/WGMaPsJcnJZCj7ZvmTmtL9>.

> **22/12/2026: la app cambió de paleta y la web la sigue.** La rama `feature/rediseno-app-2` de la app añade el azul del logo
> y las tarjetas; su `aspecto.md` aún no está en esta rama, así que los valores se copian aquí. Si la app cambia otra vez,
> se cambian las variables de `trackify.css` y esta tabla.

## Color y tarjetas (iguales que en la app)

| Variable | Claro | Oscuro | Uso |
|---|---|---|---|
| `--fondo` | `#FFFFFF` | `#0C0D0E` | Fondo |
| `--suave` | `#F3F3F3` | `#1D2022` | Tarjetas, buscador, chips |
| `--suave-2` | `#E4E4E4` | `#2D3134` | Lo que lleva fondo **dentro** de una tarjeta (campo de formulario, selector, minimapa, botón, avatar) |
| `--texto` / `--texto-2` | `#111111` / `#555555` | `#F5F5F3` / `#A5A8AB` | Texto e iconos / secundario |
| `--linea` | `#D4D4D4` | `#33373A` | Líneas finas |
| `--azul` | `#00CFFF` | `#00CFFF` | Rellenos: botón principal, barras de km |
| `--sobre-azul` | `#0B1229` | `#0B1229` | Texto sobre el azul |
| `--elegido` | `#D5F4FD` | `#18404A` | Fondo de la pestaña, opción o selector elegidos |
| `--azul-texto` | `#007591` | `#00CFFF` | Texto, enlaces, iconos, foco y líneas en azul |
| `--brillo` | `#F6F6F6` | `#43494D` | Brillo de lo que carga (los huecos, en `--suave-2`) |
| `--r-baja` … `--r-extrema` | vivos | como `--t-*` | Trazada, leyenda y puntos; `--t-*`, el ángulo tras las motos |
| `--rojo` | `#C81E1E` | `#F87171` | Errores y borrar |

- **El azul es solo para lo que se toca o está elegido** (botón principal, pestaña activa de la cabecera, opción elegida de un
  selector, enlaces, foco, campo con el cursor, punto y tramo elegidos). Nunca en títulos ni números. Los botones secundarios
  y los redondos sobre el mapa siguen grises.
- **Una tarjeta por cosa**: relleno suave, esquinas de 20px, sin borde ni sombra (`.tarjeta`). **Nunca una tarjeta dentro de
  otra**: lo que contiene tarjetas (lista de rutas, récords) va en un `.grupo` sin caja, y lo que lleva fondo dentro de una
  tarjeta usa `--suave-2`. Entre tarjetas, 12px. Los datos del Panel, de una ruta o de una moto
  van como en la app, en dos tarjetas: **Recorrido** (km en grande y una fila por tema) e **Inclinación máxima** (dos motos
  inclinadas a sus grados exactos). Son fragmentos de `fragments/datos.html`; la moto es el mismo dibujo que `DibujoMoto.kt`.
- Sin tarjetas: la cabecera de cada página, formularios de login y bienvenida, el mapa (es una imagen) y la landing.
- La landing, siempre oscura, usa el mismo azul oscuro (`#00CFFF`) en su botón principal.

## Lo que se retira de la web antigua

Era azul marino con brillos y se aleja de la app. Se quita, no se "suaviza":

- Fondo aurora animado, tarjetas de cristal (`backdrop-filter`), foco que sigue al ratón, borde que gira (`borde-vivo`).
- Degradado en titulares (`texto-degradado`) y botones con brillo (`btn-brillo`).
- Azul de marca (`#38BDF8`) y el violeta. Space Grotesk e Inter.
- Tarjetas iguales para todo y etiquetas en MAYÚSCULAS espaciadas.

Lo que ya es bueno y se queda con el estilo nuevo: la marquesina, la trazada que se dibuja, el medidor con la moto, las
franjas de los cuatro colores y la entrada al hacer scroll.

## Variables

Los tokens de la tabla de color de `aspecto.md` pasan a variables en `:root` de `trackify.css`, con el bloque de modo claro y
el de oscuro (`:root[data-tema="oscuro"]`, por defecto el del sistema). Nombres sugeridos: `--fondo`, `--suave`, `--texto`,
`--texto-2`, `--linea`, `--sobre-boton`, `--azul`, `--rojo`, `--t-baja/media/alta/extrema` (los cuatro colores de
inclinación, con valor claro y oscuro). Los nombres antiguos (`--primario`, `--superficie`, `--cristal`…) se sustituyen,
no conviven.

## Anchos y rejilla (escritorio)

- Contenedor de **1240px** como máximo, margen lateral de 40px (56px en la landing). Por debajo de 900px, una columna.
- Rejilla de 12 columnas solo para lo que lo pida; lo normal es flex con `flex-wrap` y `min-width: 0`.
- Cabecera de 72px, con línea fina abajo. La pestaña activa, con relleno suave y redonda; sin subrayados.
- Los datos de una ruta, en rejilla de 3 columnas dentro de una sola tarjeta, como en la app. El mapa a la izquierda y los datos a la
  derecha cuando hay sitio.
- En escritorio se puede usar el ancho, pero no se rellena por rellenar: más aire antes que más tarjetas.

## Mapas y gráficas en la web

- Mapa Leaflet con el mismo fondo que la app (OpenFreeMap, estilo propio claro u oscuro; ver `aspecto.md`), trazada de 5–7px con borde
  del color del fondo, salida con círculo hueco y llegada con círculo relleno. Botón redondo para ampliar y centrar.
- **La ficha del mapa** (detalle): al pasar el ratón por la ruta, o arrastrar el dedo, sale la velocidad, la inclinación y el
  kilómetro de ese punto en una tarjetita que busca un hueco sin tapar la trazada (`recorrido.js`, las mismas cuentas que
  `FichaMapa.kt`). No recibe el ratón, se mueve con `transform` y como mucho una vez por fotograma.
- Gráfica de la ruta (`ruta.js`) en **línea con ejes**, como la de la app: kilómetros abajo y grados o km/h a la izquierda,
  con unidad en cada número. Una cosa cada vez (selector Inclinación / Velocidad). Inclinación: "Izquierda" arriba y
  "Derecha" abajo, escritas y sin flechas, con línea de cero, la misma escala a los dos lados y la línea coloreada por tramos con
  los cuatro colores. Velocidad: línea del color del texto con relleno suave.
  Al pasar el ratón: línea y punto azules, el valor en grande con su kilómetro, y el mismo punto en el mapa. **Ampliar:** dos
  tiradores azules bajo la gráfica (la barra es la ruta entera) y "Ver la ruta entera". Cada punto guarda el máximo de su
  tramo; un salto de más de 1 km corta la línea.
- Minimapa de la lista de rutas: la trazada reducida (`ruta.trazada`, 60 puntos) coloreada por inclinación en un cuadrado de
  78px con `--suave-2` (lo dibuja `trackify.js`); sin GPS, el icono de cómo se grabó.
- Leyenda de los cuatro colores bajo el mapa, siempre con el rango en número (no depender solo del color).

## Tablas (admin y listas largas)

Dentro de una tarjeta: cabecera de columna pequeña y gris, filas separadas por una línea fina, 56px de alto, sin cebra. Acciones al
final de la fila, en `⋯` (o un solo icono de borrar en rojo). Buscador y orden arriba, sobre la tabla. En estrecho, la tabla
se desplaza dentro de su caja, no rompe la página.

## Landing: el mismo estilo, a lo grande

La landing es el escaparate para el tribunal y las descargas. Misma paleta y misma letra, **otra escala**:

- **La landing es siempre oscura** (clase `noche` en el `<body>`, paleta del modo oscuro), sin seguir el tema del sistema ni
  tener botón de tema: es lo que la distingue. El resto de la web sigue siendo claro u oscuro según el tema.
- **Hero:** mapa de carreteras reales de OpenStreetMap en perspectiva (`landing-mapa.js` + `carreteras.js`, un solo lienzo,
  sin librerías) con la ruta dibujándose con degradado según la curva, la moto como punto blanco, a velocidad constante, y se
  funde a negro al reiniciar. El mapa solo sale dos veces (hero y la carretera en cuatro colores): no repetirlo más. Si el equipo va por debajo de 24 fps, en móvil o con "reducir movimiento",
  se queda quieto con la ruta ya dibujada. El color y los grados tienen que cuadrar con la carretera que se ve: recta verde,
  curva cerrada naranja o roja. Por eso el giro se mide muy cerca de cada punto (~24 px por lado), no con tramos largos.
- Titular de 88–112px, peso 800, con interlineado ajustado; títulos de sección de 56px. Espacio de 100–120px entre bloques.
- Una sola idea por bloque, con mucho aire. Nada de tarjetas iguales en fila.
- Bloques: hero con titular y mapa; marquesina; medidor con la moto; "la carretera en cuatro colores" (un trozo de la ruta
  real sobre el mapa de carreteras, con avisos de las curvas más fuertes, y las franjas);
  "la misma app en el móvil y en el ordenador" (**capturas reales**, no ilustraciones); dos formas de grabar (móvil o
  dispositivo), separadas por una línea y con iconos flotantes; hardware con el esquema del dispositivo (cuatro piezas
  numeradas que se iluminan al pasar por su texto; es un esquema, no una foto); cierre con ondas suaves, línea de los cuatro colores, botón y QR (sin mapa).
- Elementos firma, en este orden de importancia: **la trazada coloreada**, el **medidor con la moto vista desde atrás**
  (la misma moto que en la app, el arco con los cuatro tramos y la moto que se inclina a cada lado) y la marquesina de datos.
- El subrayado de cuatro colores bajo el titular sustituye al degradado de texto.
- Un solo botón principal por pantalla (negro, o blanco en oscuro, redondo, 60px); lo segundo, enlace subrayado.

## Movimiento: nivel intermedio

Corto, con motivo y barato. Se anima **solo `transform` y `opacity`** (y `stroke-dashoffset` en la trazada).

- **Entrada al hacer scroll:** cada bloque sube 16–24px y aparece, una vez (`IntersectionObserver`). Con retraso escalonado
  corto (`--i`) dentro de un mismo grupo.
- **La trazada se dibuja cuando entra en pantalla**, tramo a tramo (~1,2s cada uno), no al cargar la página.
- **Números que cuentan** hasta su valor al aparecer (récords, cifras), una vez, en menos de 1,2s.
- **Medidor del hero:** la moto y el punto del arco oscilan en bucle lento (unos 7s). Es el único movimiento continuo.
- **Marquesina** en bucle lento y lineal; se pausa al pasar el ratón.
- **Hover:** el botón principal sube 2px; las filas de lista y las franjas se resaltan con el relleno suave. Nada más.
- **Cabecera:** coge fondo y línea fina al bajar.
- Dentro de la web de piloto (panel, rutas, admin) casi no hay movimiento: entrada suave de las listas y la trazada del detalle.
- **`prefers-reduced-motion`:** todo queda en su estado final, sin bucles ni entradas. Cada elemento lleva su aspecto final
  en su propio estilo y la animación solo define el punto de partida.
- Opcional, para una segunda vuelta: que la moto del hero se incline según el color del tramo al hacer scroll por el mapa.

## Prohibido por rendimiento

`backdrop-filter`, `filter: blur()` sobre áreas grandes, sombras grandes que cambian, animar `width`/`height`/`top`/`left`,
partículas, vídeo de fondo, cualquier efecto de adorno enlazado al movimiento del ratón (la ficha del mapa y la gráfica sí: dan un dato). Si un efecto nuevo hace dudar, se mide en el
portátil antes de dejarlo.

## Se nota hecho con plantilla si…

Todo va en tarjetas iguales · cada titular tiene degradado · hay azul de marca o brillos · los pasos "01 02 03" con icono en
círculo · cuatro cifras en fila sin contexto · la página serviría igual para una app de finanzas. Además, igual que en la
app: etiquetas en mayúsculas espaciadas y un icono delante de cada título.
