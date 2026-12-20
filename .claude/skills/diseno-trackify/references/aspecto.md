# Aspecto: estilo "A + B"

Elegido por Jaime el 20/12/2026: la limpieza de A, con su lista de rutas, y el detalle con mapa de B. Maquetas:
<https://claude.ai/artifact/23UVz7FDimLeEmQqRmGPva> (filas "A + B", en claro y oscuro).

**La idea:** blanco, negro y aire. El color lo ponen la carretera y la inclinación. Lo que identifica a Trackify es la
**trazada coloreada**: sale en Rutas, en el detalle y al guardar.

## Color

| Uso | Claro | Oscuro |
|---|---|---|
| Fondo | `#FFFFFF` | `#0C0D0E` |
| Relleno suave (buscador, chips, pestaña activa) | `#F3F3F3` | `#1D2022` |
| Texto, iconos activos y botón principal | `#111111` | `#F5F5F3` |
| Texto sobre el botón principal | `#FFFFFF` | `#0C0D0E` |
| Texto secundario | `#666666` | `#A5A8AB` |
| Líneas finas | `#EBEBEB` | `#33373A` |
| Punto elegido y posición en el mapa | `#0057E0` | `#6EA8FF` |
| Grabando, errores y borrar | `#DC2626` | `#F87171` |

Inclinación (los `tumbada_*`; los tramos no cambian): menos de 15°, 15–30°, 30–40° y más de 40°.

- El color de inclinación solo se usa para inclinación. Ni la velocidad va en verde ni el tiempo en azul.
- El azul solo existe en mapas y gráficas. No es color de botón.
- Nunca depender solo del color: el número o el lado van siempre al lado.

## Letra

**Figtree** (Google Fonts, licencia OFL), en lugar de Space Grotesk y Roboto. Una sola familia. En la app,
`@font/figtree` para todo y `@font/figtree_grande` (800) para títulos y números grandes; nunca poner otra fuente.

| Uso | Tamaño | Peso |
|---|---|---|
| Inclinación en marcha | 120sp | 800 |
| Velocidad en marcha | 84sp | 800 |
| Título de pestaña | 32sp | 800 |
| Nombre de ruta en el detalle | 26sp | 800 |
| Dato | 24–26sp, con la unidad a la mitad | 700 |
| Título de sección, nombre en lista | 17sp | 700 |
| Texto | 16sp | 400 |
| Etiqueta de dato, secundario | 13–14sp | 400–500 |

- La etiqueta, pequeña y gris, encima del dato. Sin mayúsculas espaciadas.
- Nada por debajo de 12sp.

## Espacio y forma

- Margen lateral de 24dp (20dp con mapas o fotos anchos). Entre bloques, 28–32dp; dentro de un bloque, 8–16dp.
- **Se separa con espacio, no con cajas.** Una lista lleva como mucho una línea fina. Fondo propio solo en lo que se
  toca (buscador, chips) o en lo que es una imagen (mapa, foto).
- Prohibido el patrón antiguo: tarjeta gris azulada, con borde de 1dp y esquinas de 20dp, para todo.
- Esquinas: botón principal y barra, redondos del todo; mapas y fotos, 20dp; miniaturas y chips, 12–16dp; hojas
  inferiores, 24dp arriba.
- Sombra solo en lo que flota: barra de pestañas y botones sobre el mapa.

## Piezas

- **Botón principal:** 60dp de alto, a lo ancho, redondo, negro (blanco en oscuro), 17sp. "Finalizar ruta" igual: el
  rojo queda para borrar.
- **Botón secundario:** mismo alto, relleno suave o solo texto.
- **Barra de pestañas:** flotante, a 20dp de los bordes, 68dp de alto; la activa con relleno suave e icono más grueso.
  Las listas dejan hueco debajo para no quedar tapadas.
- **Barra de arriba sobre un mapa o foto:** botones redondos flotantes; al bajar, coge fondo y título (`BarraFlotante`).
- **Chips y buscador:** 44–52dp, relleno suave y sin borde.
- **Iconos:** de línea, 24dp, trazo de 1,8 y puntas redondas, todos de la misma familia. La moto es para motos y el chip
  para el dispositivo.
- **Rejilla de datos:** 2 o 3 columnas sin cajas.

## Mapas

- Fondo claro y apagado para que mande la trazada; en oscuro, mapa oscuro.
- Trazada de 5–7dp con borde blanco (o del color del fondo en oscuro), coloreada por inclinación. Salida con círculo
  hueco y llegada con círculo relleno.
- A sangre en el detalle; con esquinas de 20dp en Guardar ruta.
- **Minimapa de la lista:** cuadrado de 88dp con relleno suave, esquinas de 16dp y solo la trazada, de 3,5dp. Sin mapa de
  fondo: se lee mejor en pequeño y no hay que cargar un mapa por fila.
- OpenStreetMap se apaga con un filtro de color (`MapaRutaHelper`); la atribución se queda visible.

## Gráficas

- **Barras, no picos:** unas 40 a lo ancho, cada una con el máximo de su tramo. Una ruta larga punto a punto no se lee. Para
  ver curva a curva se amplía con dos dedos o doble toque.
- Inclinación: derecha hacia arriba, izquierda hacia abajo, con línea de cero y los colores de inclinación.
- Velocidad: barras negras (blancas en oscuro).
- Sin rejilla; solo inicio, mitad y final. Al tocar, las demás barras se apagan, el valor sale encima en azul y el mismo
  punto en el mapa.
- Las rutas antiguas no guardan el lado: salen solo hacia arriba; no se inventa.

## Movimiento

- Corto y con motivo: la aguja, el paso de antes de salir a en marcha, y la trazada que se dibuja al abrir el detalle.
- Nada que se mueva en marcha salvo los datos. Respetar "quitar animaciones" de Android.

## Se nota hecho con plantilla si…

Todo va en tarjetas iguales · cada dato tiene un color porque sí · etiquetas en MAYÚSCULAS espaciadas · un icono delante
de cada título · degradados o brillos · la pantalla serviría igual para una app de finanzas.
