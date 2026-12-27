# Rutas sin conexión, aviso de moto y km por mes

Aprobado por Jaime el 27/12/2026. Rama `feature/rutas-sin-conexion`.

## Rutas sin conexión

**Problema:** al acabar una ruta sin cobertura había que quedarse en "Guardar ruta" reintentando; hasta subirla no se podía empezar otra.

**Qué hace:** si no se puede subir, la ruta se queda en el móvil con sus fotos y se sube sola cuando vuelve internet, aunque la
app esté cerrada. En Rutas sale un aviso con "Subir"; al tocarlo se ven y se puede borrar alguna.

**Opciones:**

| | A favor | En contra |
|---|---|---|
| Subir al volver a abrir la app | Muy sencillo | Si no la abres, la ruta sigue solo en el móvil |
| **WorkManager (elegida)** | Android la sube con la app cerrada y tras reiniciar el móvil | Una librería más; Android decide el momento exacto |
| Servicio propio en segundo plano | Control total | Gasta batería y Android lo corta |

**Decisiones:**

- Cada ruta lleva una clave única (`claveSubida`). Si el servidor la guardó pero la respuesta se perdió, al repetir devuelve la
  misma ruta en vez de crear otra. Es única por usuario y opcional: las versiones anteriores de la app no la mandan.
- Primero se sube la ruta y luego las fotos. Si se corta a mitad, sigue por la foto que tocaba.
- Un fallo de red o del servidor se reintenta. Si el servidor rechaza la ruta, no se insiste: se queda en la lista y lo dice.
- Las rutas van con la cuenta que las grabó: al cerrar sesión se quedan y se suben al volver a entrar con ella. Al eliminar la
  cuenta se borran.
- La moto se elige con la lista guardada en el móvil.
- Si el servidor no contesta, a los 10 s sale "Subir más tarde".
- Las rutas sin subir no van en la copia de seguridad de Google.

## Aviso de moto

Para quien no tiene ninguna moto: "¿Con qué moto la has hecho?" en el detalle de una ruta sin moto (con la ✕ no vuelve) y una sola
notificación, al día siguiente a las 18:00. **Iniciar ruta nunca pide nada:** quien lo pulsa quiere salir ya.

## Km por mes en la web

Barras de los 12 últimos meses en el Panel, como en Datos de la app. Se calculan en el servidor (`KmMes`) con las rutas que ya
carga el Panel, sin tablas nuevas.
