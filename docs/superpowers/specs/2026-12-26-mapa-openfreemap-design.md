# Mapa nuevo: OpenFreeMap con el estilo de Trackify

Fecha: 26/12/2026 · Rama `feature/mapa`

## Qué problema había

El fondo de OpenStreetMap apagado con un filtro quedaba sucio y pixelado, y en oscuro costaba leer los nombres. Además
`osmdroid`, la librería del mapa de la app, está archivada desde noviembre de 2024.

## Qué se ha elegido y por qué

| Opción | Por qué sí o por qué no |
| --- | --- |
| **OpenFreeMap** (elegida) | Gratis, sin clave ni límite de uso, y permite uso comercial. Son datos, no imágenes: el estilo lo ponemos nosotros. A cambio, no dan garantía de servicio. |
| CARTO | Bonito, pero sus condiciones no dejan enseñar el mapa en un vehículo en marcha. |
| MapTiler y Stadia | El plan gratis no permite uso comercial. |
| Seguir con OpenStreetMap | Es lo que no gustaba, y sus servidores no son para apps con muchos usuarios. |

Pagar no merece la pena por ahora. Si OpenFreeMap fallara, se cambian dos direcciones en el generador del estilo.

## Cómo está hecho

- **Un solo estilo, dos versiones.** `herramientas/generar-estilo-mapa.py` tiene los colores y las capas y escribe
  `claro.json` y `oscuro.json` en la app (`assets/mapa/`) y en la web (`static/js/estilo-mapa/`). Los JSON no se tocan a mano.
- **Web:** Leaflet se queda; solo cambia el fondo (`ponerFondo` en `mapa-comun.js`, con MapLibre GL). Trazada, avisos y gráfica, igual.
- **App:** MapLibre en vez de osmdroid. `MapaRuta` envuelve el mapa de cada pantalla y sigue su ciclo de vida;
  `MapaRutaHelper` guarda lo común. La trazada va por colores (`tramosDeColor`, con test) y se corta donde no hubo GPS.
- Variante **OpenGL** de MapLibre: la normal pide Vulkan, que los móviles antiguos no tienen.
- La atribución (OpenFreeMap, OpenMapTiles, OpenStreetMap) es obligatoria y está siempre a la vista.

## Lo que cuesta

- La APK pasa de unos 7,6 MB a unos 14,7 MB, ya sin el código para emuladores y comprimida.
- De lejos no salen las carreteras pequeñas: los datos solo las traen al acercarse.
- Sin conexión se ve la trazada, pero no el fondo de las zonas que no se hayan visto antes.
