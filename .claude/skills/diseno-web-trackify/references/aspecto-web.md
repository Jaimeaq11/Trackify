# Aspecto de la web

**Se parte de [`aspecto.md` de la app](../../diseno-trackify/references/aspecto.md)**: paleta clara y oscura, Figtree, colores
de inclinación, espacio sin cajas, botones, esquinas, mapas y gráficas. Aquí solo va lo que cambia por ser web o por ser la
landing. Si algo no está aquí, vale lo de la app. Maquetas: <https://claude.ai/artifact/WGMaPsJcnJZCj7ZvmTmtL9>.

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
- Los datos de una ruta, en rejilla de 3 columnas sin cajas, como en la app. El mapa a la izquierda y los datos a la
  derecha cuando hay sitio.
- En escritorio se puede usar el ancho, pero no se rellena por rellenar: más aire antes que más tarjetas.

## Mapas y gráficas en la web

- Mapa Leaflet con el mismo tratamiento que OSMDroid: apagado y claro (oscuro en modo oscuro), trazada de 5–7px con borde
  del color del fondo, salida con círculo hueco y llegada con círculo relleno. Botón redondo para ampliar y centrar.
- Gráfica de la ruta (`ruta.js`) en **barras** (unas 40), con la inclinación a cada lado de una línea de cero, y velocidad en
  negro (blanco en oscuro). Al pasar el ratón por una barra, las demás se apagan, el valor sale encima en azul y el mismo
  punto se marca en el mapa. Sin rejilla; solo inicio, mitad y final.
- Leyenda de los cuatro colores bajo el mapa, siempre con el rango en número (no depender solo del color).

## Tablas (admin y listas largas)

Sin cajas: cabecera de columna pequeña y gris, filas separadas por una línea fina, 56px de alto, sin cebra. Acciones al
final de la fila, en `⋯` (o un solo icono de borrar en rojo). Buscador y orden arriba, sobre la tabla. En estrecho, la tabla
se desplaza dentro de su caja, no rompe la página.

## Landing: el mismo estilo, a lo grande

La landing es el escaparate para el tribunal y las descargas. Misma paleta y misma letra, **otra escala**:

- Titular de 88–112px, peso 800, con interlineado ajustado; títulos de sección de 56px. Espacio de 100–120px entre bloques.
- Una sola idea por bloque, con mucho aire. Nada de tarjetas iguales en fila.
- Bloques: hero con titular y medidor; marquesina; "la carretera en cuatro colores" (mapa con la trazada y las franjas);
  "la misma app en el móvil y en el ordenador" (**capturas reales**, no ilustraciones); dos formas de grabar (móvil o
  dispositivo), separadas por una línea; cierre con botón y QR.
- Elementos firma, en este orden de importancia: **la trazada coloreada**, el **medidor con la moto vista desde atrás**
  (blanco y negro, el arco con los cuatro tramos y la moto que se tumba a cada lado) y la marquesina de datos.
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
partículas, vídeo de fondo, cualquier efecto enlazado al movimiento del ratón. Si un efecto nuevo hace dudar, se mide en el
portátil antes de dejarlo.

## Se nota hecho con plantilla si…

Todo va en tarjetas iguales · cada titular tiene degradado · hay azul de marca o brillos · los pasos "01 02 03" con icono en
círculo · cuatro cifras en fila sin contexto · la página serviría igual para una app de finanzas. Además, igual que en la
app: etiquetas en mayúsculas espaciadas y un icono delante de cada título.
