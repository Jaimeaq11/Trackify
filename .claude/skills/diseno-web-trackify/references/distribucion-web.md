# Distribución de la web: dónde va cada cosa

La web se usa **sentado, con tiempo y con ratón**. La app graba y la web revive. Por eso no hay "en marcha", ni miradas de
2 segundos, ni botón principal pegado abajo. Lo que sí se hereda de la app: los nombres, el orden de importancia y el
sitio lógico de cada acción (mira [`mapa.md` de la app](../../diseno-trackify/references/mapa.md)).

## 1. Las situaciones

| Situación | Cómo está | Qué necesita | Consecuencia |
|---|---|---|---|
| Descubrir Trackify | Llega a la landing (tribunal, un amigo, un QR) | Entender qué es y bajarse la app | Hero claro, una descarga principal, prueba visual |
| Entrar | Tiene cuenta o va a crearla | Acceso rápido | Login y registro sin distracciones; Google debajo |
| Revivir una ruta | En casa, con ganas de ver el mapa | Mapa y gráfica a la vez, detalle | Detalle a dos columnas, gráfica a todo el ancho |
| Repasar el historial | Buscando una salida | Buscar, filtrar, abrir | Lista con filtros arriba, igual que en la app |
| Mirar números | Curiosidad | Totales y récords | Panel con totales y récords; cada récord abre su ruta |
| Cuidar sus motos | De vez en cuando | Datos de la moto y su dispositivo | Motos y su ficha, sin mezclar con ajustes |
| Ajustar la web | Rara vez | Tema, cuenta | Ajustes en una sola página |
| Administrar (admin) | Soporte o moderación | Encontrar y actuar sin romper nada | Tablas con búsqueda y acciones peligrosas separadas y en rojo |

## 2. Qué va en cada sitio

Para algo nuevo, responde en orden y quédate con el primer "sí".

**Acciones y opciones**
1. ¿Se hace con una ruta concreta (editar, eliminar, exportar, compartir)? → el **detalle de esa ruta** (menú ⋯).
2. ¿Se hace con varias rutas (buscar, filtrar, ordenar, borrar varias, comparar)? → **Rutas**, sobre la lista.
3. ¿Suma o compara salidas (totales, récords, evolución)? → **Panel**.
4. ¿Es de una moto o de su dispositivo? → la **página de esa moto**.
5. ¿Dice quién eres (foto, nombre, país, descripción)? → **Perfil**.
6. ¿Cambia cómo se ve o se comporta la web y se toca de vez en cuando (tema, enlaces de la cuenta)? → **Ajustes**.
7. ¿Es de la cuenta (contraseña, cerrar sesión, eliminar)? → **Ajustes › Cuenta**.
8. ¿Es información (versión, privacidad, descargar la app)? → pie de página y `/privacidad`.
9. ¿Solo lo hace un admin? → **Administración**, y nunca en las páginas del piloto.

En corto: **Perfil es lo que eres y lo que tienes; Ajustes es cómo quieres que funcione.** Si algo se toca a menudo, no es un
ajuste: va junto a lo que afecta. Si dos sitios parecen igual de buenos, se propone uno con el motivo y, cuando se aprueba, se
añade aquí y en `mapa-web.md`.

**Datos:** los mismos que en la app (tabla de `distribucion.md`, sin "en marcha"). En el detalle de ruta, los seis datos van
completos; en la lista, resumidos; el mismo dato no sale dos veces en la misma página.

## 3. Reglas de colocación

- **Un solo botón principal por zona**, negro (blanco en oscuro). Lo demás, relleno suave o enlace. Al formulario, "Guardar"
  principal a la derecha del pie; "Cancelar" como enlace a su izquierda.
- **Editar, eliminar y exportar algo:** menú ⋯ arriba a la derecha de ese algo. Como mucho un icono suelto a su lado.
- **Añadir:** junto a lo que se añade ("Añadir fotos" en la sección Fotos).
- **Lo que pierde datos** pide confirmación en un diálogo, en rojo y con el verbo exacto ("Eliminar ruta"). Nunca un `confirm()`
  del navegador. Con dos botones: el seguro sin relleno, el destructivo en rojo.
- Izquierda y derecha siempre en su lado, con flecha y número (← 41,5° · 38,0° →).
- Una sección vacía dice qué saldrá y cómo llenarla.
- Los avisos de algo ya hecho: toast arriba a la derecha que desaparece. Los estados que duran (sin conexión, error), fijos.
- Textos como en la app: "descripción", "inclinación", "en marcha", "dispositivo"; verbo y objeto en los botones; sin jerga
  (ni ESP32, ni BLE, ni IMU).

## 4. Navegación

- **Cabecera fija de 72px** con logo a la izquierda, pestañas **Panel, Rutas, Mapa, Motos, Perfil** al centro y la cuenta a la
  derecha (avatar con menú: Mi perfil, Ajustes, Administración si es admin, Cerrar sesión). En estrecho, las pestañas pasan a
  un menú.
- **Una página de detalle** lleva flecha "‹ Rutas" arriba a la izquierda, no migas de pan.
- **Ajustes** no es pestaña: sale del menú de la cuenta (igual que en la app, ⚙ dentro de Perfil).
- Sin barra lateral para el piloto: hay pocas secciones y el ancho se usa para el contenido. El admin tiene su propia fila de
  pestañas bajo la cabecera.

## 5. Páginas

### Landing (`/`)
1. Cabecera: logo, "Cómo funciona", "Dispositivo", "Descargar", "Entrar" (o "Ir a mi panel" si ya hay sesión).
2. Hero: titular, una frase, **"Descargar la app"** como único botón principal y "Crear cuenta" como enlace; medidor con la
   moto a la derecha, con las máximas izquierda y derecha debajo. "Tus rutas son privadas" en pequeño.
3. Marquesina de datos.
4. "La carretera, en cuatro colores": un trozo de la ruta real dibujándose sobre el mapa, con avisos de las curvas más fuertes, y las franjas con su rango.
5. "La misma app, en el móvil y en el ordenador": capturas reales (Grabar, Rutas, detalle en la web).
6. Dos formas de grabar: con el móvil o con el dispositivo.
7. Hardware pensado para la moto: esquema del dispositivo con cuatro piezas numeradas y su lista, más tres notas (uno por moto, PIN propio, se vincula desde la app).
8. Cierre: "Tu próxima ruta empieza aquí", crear cuenta y QR de descarga (en móvil, botón en lugar del QR).
9. Pie: marca, créditos del TFG, OpenStreetMap, Privacidad, App Android.

### Login, registro, recuperar y verificar
Una columna centrada y estrecha (420px): logo, campos, botón principal, "Continuar con Google" debajo, enlaces de texto al
final. Sin panel lateral animado. Errores bajo el campo. El resto de pantallas de cuenta (recuperar, restablecer, verificar)
usan la misma caja.

### Bienvenida
Un paso por pantalla, como en la app (nombre, moto, foto, país, descripción; todo opcional), con progreso arriba, "Volver" y
"Saltar", y "Continuar" como principal. Marca y modelo con sugerencias.

### Panel (`/panel`)
1. Saludo y una línea de resumen. A la derecha, "Mis rutas" como botón principal y "Ver mapa" como secundario.
2. Seis totales en 3 × 2 dentro de **una sola tarjeta**, igual que en el detalle de ruta: rutas, distancia, en marcha / tumbada izquierda, tumbada derecha, velocidad máxima (cada lado en su casilla). Si hubo paradas, encima va la fila En marcha, Parado y Total, y "en marcha" deja su casilla.
3. Gráfica de kilómetros por mes (o por día al elegir un mes), con el periodo arriba (Todo, Año, Mes), como en Datos de la app.
4. Récords: una tarjeta por récord (tumbada izquierda, derecha, ruta más larga); cada uno abre su ruta.
5. Rutas recientes: las cinco últimas, como en la lista.

> Pendiente: la app ahora separa Datos en **Resumen / Récords**, con arco de inclinación y trazada en cada récord. Falta decidir
> si el Panel se parte igual (necesita la gráfica de km por mes, que pide backend).

### Rutas (`/rutas`)
1. Título, buscador y filtros en una fila (fechas, moto, grabada con, orden), con el número de filtros puestos. Sin recarga.
2. Una tarjeta por ruta, la más reciente primero, **todas del mismo alto**: minimapa con la trazada a la izquierda; nombre,
   fecha y distancia y tiempo en medio; si hay fotos, una pequeña con "+N" en un hueco a la derecha. La inclinación no sale en
   la lista. Toda la tarjeta abre el detalle.
3. Una columna de tarjetas.

### Detalle de ruta (`/rutas/{id}`)
1. Flecha "‹ Rutas", nombre grande, fecha · moto · grabada con. A la derecha, ⋯ (editar, eliminar).
2. **Dos columnas:** mapa a la izquierda con la trazada coloreada y la leyenda; a la derecha, una tarjeta con los seis datos
   en 3 × 2 (con la fila En marcha, Parado y Total encima si hubo paradas), otra de fotos y otra de descripción.
3. **Tarjeta de la gráfica a todo el ancho** debajo: selector Inclinación / Velocidad, gráfica de línea con ejes, el punto
   sincronizado con el mapa y los tiradores para ampliar un tramo.
4. Las fotos se abren en un visor a pantalla completa con flechas, cerrar y eliminar (no en otra pestaña).

### Mapa (`/mapa`)
Las rutas de **un periodo** sobre un mapa a pantalla casi completa, coloreadas; **nunca todas a la vez** (sería una maraña). Selector de periodo arriba a la izquierda: último día con rutas (por defecto), 7 días, 30 días, 3 meses, último año o elegir fechas. La lista lateral enseña solo las de ese periodo. Al pasar por una, su nombre; al hacer clic, abre el detalle.

### Motos y Moto
Una tarjeta por moto con foto y dispositivo. Ficha de moto: nombre, tarjeta con la ficha (**un dato por línea**), tarjeta con sus
números (rutas, distancia, tiempo, velocidad máxima, récord de cada lado) y tarjeta del dispositivo (estado y desvincular, o vincular). ⋯ para
editar y eliminar la moto. El formulario de moto, en una columna con "Guardar" abajo.

### Perfil y Editar perfil
Foto, nombre, país y descripción; lápiz para editar. Sin estadísticas (viven en el Panel). Editar perfil en una página con
campos y foto; la foto se recorta eligiendo el encuadre, no solo por el centro.

### Ajustes
Una tarjeta por grupo, con el título del grupo encima en pequeño y gris: **Apariencia** (tema: sistema, claro u oscuro), **Cuenta** (correo, cambiar contraseña, cerrar sesión,
eliminar cuenta al final y en rojo) y **Acerca de** (versión, privacidad, descargar la app). Interruptor en lo de sí o no.

## 6. Administración (`/admin`)

Es una zona de trabajo: más densa que la del piloto, pero con el mismo estilo.

- **Cabecera** igual que el resto y, debajo, la fila de pestañas **Resumen, Usuarios, Rutas, Dispositivos** (`admin-nav`).
- **Resumen:** totales globales en rejilla (usuarios, rutas, dispositivos) y lo que pide atención (cuentas sin verificar,
  dispositivos libres). Sin gráficas decorativas.
- **Usuarios / Rutas / Dispositivos:** buscador y orden sobre una tabla. Una fila abre su ficha. Acciones frecuentes
  (enviar recuperación, cambiar rol) en la ficha, en su sección.
- **Acciones peligrosas** (eliminar usuario, bloquear, eliminar ruta o dispositivo, liberar un dispositivo): al final de la
  ficha, en una sección propia "Zona de riesgo", en rojo y con diálogo de confirmación que nombra al afectado ("Eliminar a
  Jaime y sus 12 rutas"). Nunca en una fila de la tabla sin confirmar.
- Nadie se queda sin administradores: si una acción lo impide, el botón sale desactivado y dice por qué al lado.
- Alta de dispositivo: formulario de dos campos (serie y PIN) en la pestaña Dispositivos, encima de la tabla.

## 7. Estados y responsive

- Cargando (esqueleto sin animar pesada), vacío (qué saldrá y cómo llenarlo), error (qué pasó y cómo reintentar) y sin
  conexión, en cada página con datos.
- A 1024px: una columna en el detalle (mapa arriba, datos debajo). En ancho de móvil: cabecera con menú, tablas del admin con
  scroll horizontal y rejillas de 3 columnas a 2.
