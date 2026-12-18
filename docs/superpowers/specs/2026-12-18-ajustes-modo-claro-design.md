# Ajustes y modo claro en la app — diseño

Aprobado por Jaime el 18/12/2026. Rama `feature/ajustes-modo-claro`, desde `master`.

**Para qué:** que la app se lea bien a pleno sol y que los ajustes tengan su propia pantalla.

## Qué se ve

- Perfil lleva un ⚙️ en la barra de arriba que abre **Ajustes**. Perfil se queda con los datos, las estadísticas y Mis motos.
- **Apariencia:** interruptor *Modo oscuro*, activado de serie.
- **Grabación:** interruptor *Pantalla encendida al grabar*, activado de serie; *Permisos y batería* abre los ajustes de Android de la app (en Xiaomi el ahorro de batería puede cortar la grabación).
- **Dispositivo:** *Calibrar sensor*, deshabilitado con el motivo si no hay dispositivo conectado.
- **Cuenta:** *Cambiar contraseña* (abre `/recuperar` en la web, como el login) y *Cerrar sesión*.
- **Acerca de:** *Política de privacidad* (`/privacidad`) y la versión.
- **Zona peligrosa:** *Eliminar cuenta*, igual que hasta ahora.

## Reglas

- Los ajustes se guardan en el móvil, en un fichero de preferencias aparte del de la sesión: cerrar sesión no los borra.
- El mapa y los colores de la tumbada también cambian: en claro, mapa normal de OSM y tonos más oscuros para que se lean sobre blanco.
- Cambiar de tema rehace las pantallas abiertas: la ruta que se graba o se está subiendo no se pierde ni se duplica, y no se mezclan pestañas.

**Fuera:** mph, idiomas, avisos al superar un ángulo, opción "igual que el móvil" (se puede añadir después).

## Formas de hacerlo

- **Recursos claro/oscuro de Android (elegida):** `values/` y `values-night/` con los mismos nombres de color; Android elige solo.
- **Dos temas aplicados a mano:** descartada; obliga a tocar cada pantalla y los colores que se piden desde Kotlin.
