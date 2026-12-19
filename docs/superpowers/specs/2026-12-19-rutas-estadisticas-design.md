# Bloque 3: rutas y estadísticas — diseño

Aprobado por Jaime (19/12/2026). Rama `feature/rutas-estadisticas`, desde `master`.

**Para qué:** encontrar una ruta entre muchas, ver de un vistazo las fotos y tener los totales y récords en un sitio propio, con todos los datos igual de claros. Puntos 1, 6, 12 y 15 de la lista de mejoras.

## Qué se ve en la app

**Barra de abajo:** Telemetría · Mis rutas · Estadísticas · Perfil.

**Estadísticas (pestaña nueva)**

```text
[ Todo ] [ 2026 ▾ ] [ Mes ▾ ]

 Rutas            Distancia
 23               1.240,5 km
 En marcha        Media por ruta
 31 h 20 min      53,9 km

 Km por mes, último año
 Noviembre 2026 · 640,2 km
 ▁ ▂   ▅     ▇ █ ▃

 Récords
 Tumbada izquierda  |  Tumbada derecha
 ← 41,5°            |  38,0° →
 6 dic 2026         |  2 nov 2026
 Curvas de Aracena  |  Sierra Norte
    Velocidad máxima     112 km/h …                         ›
    Ruta más larga       186,3 km …                         ›
    Más tiempo en marcha 3 h 10 min …                       ›
```

- Las cuatro cifras de arriba, del mismo tamaño. Cada récord abre su ruta.
- Gráfica de barras con los km de cada mes (los últimos 12, o los del año elegido) o de cada día si se elige un mes. Al tocar una barra se ve su valor.
- El periodo cambia los totales, la gráfica y los récords. Solo se ofrecen los años y meses con rutas. Sin rutas en ese periodo, se dice; sin ninguna ruta, botón para grabar la primera.
- Un récord a 0 (por ejemplo, sin curvas a un lado) sale como "—" y no abre nada.

**Perfil:** se queda con foto, datos, descripción y Mis motos. Las estadísticas se van a su pestaña.

**Mis rutas**
- Debajo de los datos de cada ruta, hasta 3 fotos en pequeño y "+2" si hay más. Sin fotos, la tarjeta queda como ahora. Tocarlas abre la ruta.
- Buscador por nombre (sin importar tildes ni mayúsculas) y una fila de filtros: Orden, Moto, Fechas, Grabada con y, si hay algo puesto, Limpiar.
  - Orden: más recientes, más largas, mayor tumbada, más tiempo en marcha.
  - Fechas: últimos 7 días, 30 días, 3 meses, último año o elegir desde y hasta.
  - Moto solo sale si hay más de una.
- Arriba, "8 de 23 rutas" al filtrar. Si no sale ninguna, "Ninguna ruta con esos filtros" y botón Limpiar. Los filtros se mantienen al cambiar de pestaña, no al cerrar la app.

**Foto en grande:** al tocar una foto en el detalle de la ruta se abre a pantalla completa, con "2 de 5", zoom, deslizar para pasar y papelera (pregunta antes de borrar).

**Tumbada a cada lado:** "← 41,5°" y "38,0° →" en grande, uno junto a otro, en lugar de la línea gris "Izq. · Der.". En el detalle de ruta y en el de cada moto, con la velocidad, la distancia y la duración al mismo tamaño.

## Qué cambia en la web

- Miniaturas en la lista de rutas, y filtros por fechas y por origen junto a los de ahora.
- Récords de tumbada izquierda y derecha en el Panel, cada uno con su ruta, y las flechas en el detalle de ruta, el perfil y la moto.
- No hay página nueva: el Panel ya es la de estadísticas.

## Cómo se hace

- **Filtros y estadísticas en el móvil:** la app ya recibe todas las rutas (sin los puntos), así que filtra y suma ahí, al instante y sin más peticiones. Dos clases sin nada de Android, `FiltroRutas` y `EstadisticasRutas`, con tests. Si alguien llegara a miles de rutas habría que paginar en el servidor; hoy no hace falta.
- **Miniaturas:** las fotos se guardan a 1600 px y bajar tres por ruta gastaría muchos datos. Al subir una, el servidor guarda también una copia de unos 300 px y su dirección en una columna nueva y opcional, `foto_ruta.mini_url`. Las fotos de antes (y las WEBP, que Java no sabe leer) usan la original. Al borrar una foto, una ruta o la cuenta se borran las dos copias.
- **Listado de rutas:** `GET /api/rutas` añade las fotos de cada ruta, sacadas con una sola consulta para todas, no una por ruta. La `v1.4` ignora el dato nuevo.
- Al ser una columna y no una tabla, no hay que tocar el RLS.

## Alternativas

- **Filtrar en el servidor:** vale para miles de rutas, pero cada cambio de filtro sería una petición con espera.
- **Pedir a Supabase las miniaturas:** redimensiona al vuelo, pero es de pago.
- **Estadísticas dentro de Mis rutas:** ahorra una pestaña, pero mezcla buscar una ruta con ver el resumen.

## Pruebas

- Tests de los filtros (combinados, tildes, fechas en los límites), las estadísticas (periodos, empates, récords a 0) y, en el servidor, las miniaturas (crear, borrar, foto que no se puede leer) y que el listado no haga una consulta por ruta.
- En el Xiaomi, en claro y oscuro: con fotos, sin fotos, sin rutas y sin conexión. La web, en el navegador.

## Fuera

Compartir estadísticas, filtrar por distancia o tumbada mínimas y guardar filtros.
