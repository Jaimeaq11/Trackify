# Mapa de la web: el sitio de cada botón

Cada acción tiene **un solo sitio**. Antes de añadir, mover o quitar un botón, un ajuste o un dato, búscalo aquí; al terminar,
actualiza la fila en el mismo commit. Lo que existe también en la app va en el mismo sitio lógico que en
[`mapa.md`](../../diseno-trackify/references/mapa.md) y se llama igual.

Zonas: **cabecera** (barra fija de arriba), **⋯** (menú arriba a la derecha de lo que afecta), **sobre la lista** (buscador
y filtros), **en su sección** (pegado a lo que afecta), **pie** (al final de un formulario o de la página).

> Estado (22/12/2026): la web ya cumple este mapa (rama `feature/rediseno-web`), con el azul y las tarjetas de la app. La foto de perfil se encuadra en un diálogo (círculo fijo, se arrastra y amplía). El Panel enseña recorrido, inclinación máxima, km por mes, otros récords y rutas recientes en una sola página (hay sitio), sin pestañas Resumen / Récords.

## Parte pública

| Página | Acción | Zona |
|---|---|---|
| Landing | Descargar la app | Hero, botón principal (y de nuevo en el cierre) |
| Landing | Datos del hero (inclinación y distancia) | Hero, abajo a la derecha, solo lectura (simulados sobre el mapa) |
| | Crear cuenta | Enlace junto al botón del hero, y botón principal en el cierre |
| | Entrar / Ir a mi panel | Cabecera, a la derecha |
| | Cómo funciona, Dispositivo, Descargar | Cabecera, enlaces |
| | Privacidad; Normas; App Android | Pie |
| Login | Iniciar sesión | Pie del formulario, botón principal |
| | Continuar con Google | Debajo del principal |
| | ¿Has olvidado la contraseña? | Bajo el campo de contraseña |
| | Crear cuenta | Al final, como texto |
| | Mostrar la contraseña | Dentro del campo |
| Registro | Crear cuenta; Google debajo | Pie del formulario |
| Recuperar, restablecer, verificar | Enviar enlace; cambiar contraseña; reenviar verificación | Pie, botón principal |

## Parte del piloto

| Página | Acción | Zona |
|---|---|---|
| Bienvenida | Continuar | Pie, botón principal |
| | Volver; Saltar | Arriba, a izquierda y derecha |
| Cabecera (toda la parte privada) | Panel, Rutas, Mapa, Motos, Perfil | Pestañas del centro |
| | Mi perfil, Ajustes, Administración (solo admin), Cerrar sesión | Menú de la cuenta, a la derecha |
| Panel | Mis rutas | Arriba a la derecha, botón principal |
| | Ver mapa | Arriba a la derecha, secundario |
| | Ver los km de cada mes (o día, si solo hay un mes con rutas) | En su tarjeta, solo lectura (no se elige periodo) |
| | Abrir la ruta de un récord, de la inclinación máxima de un lado o una reciente | Clic en la fila, en su nombre bajo la moto o en la tarjeta. Velocidad e inclinación máximas llevan al punto del mapa donde se hicieron (`?ver=`) |
| Rutas | Buscar; filtrar (fechas, moto, grabada con); ordenar | Sobre la lista |
| | Abrir una ruta | Clic en la tarjeta |
| Detalle de ruta | Volver a Rutas | Arriba a la izquierda, "‹ Rutas" |
| | Editar; eliminar | ⋯ |
| | Ampliar el mapa; centrar la ruta | Botones redondos sobre el mapa |
| | Cambiar la gráfica (Inclinación / Velocidad) | Encima de la gráfica |
| | Ver la velocidad y la inclinación de un punto | Pasar el ratón por la ruta en el mapa (con el dedo, tocar o arrastrar por ella) o por la gráfica |
| | Dejar un punto fijo; quitarlo | Clic en la ruta; clic fuera de ella |
| | Ver una curva en el mapa | Clic en su fila, en la tarjeta Curvas |
| | Ver todas las curvas, de la más inclinada a la menos | Botón de la tarjeta Curvas |
| | Ampliar un tramo de la gráfica | Tiradores debajo (y "Ver la ruta entera") |
| | Añadir fotos | En Fotos |
| | Abrir una foto; eliminarla | Clic en la foto; en el visor, arriba a la derecha |
| Editar ruta | Nombre, moto, descripción | En su sección |
| | Guardar cambios; Cancelar | Pie, a la derecha; Cancelar como enlace a su izquierda |
| Mapa | Elegir el periodo que se ve (día, 7 días, 30 días, 3 meses, año o fechas) | Arriba del lateral, bajo el título |
| | Abrir una ruta | Clic en la trazada |
| Motos | Añadir moto | Al final de la lista (y arriba a la derecha si está vacía) |
| | Abrir una moto | Clic en la tarjeta |
| Moto | Añadir o cambiar la foto (se sube al elegirla); quitarla | Bajo la foto, botón "Añadir/Cambiar foto" |
| | Vincular, calibrar o desvincular el dispositivo | En su sección Dispositivo |
| | Editar; eliminar | ⋯ |
| Formulario de moto | Marca y modelo, a mano (las sugerencias, solo en la app); cambiar foto | En su campo; en la foto |
| | Guardar; Cancelar | Pie |
| Perfil | Editar perfil | Arriba a la derecha, icono de lápiz |
| | Ajustes | Menú de la cuenta |
| Editar perfil | Cambiar y encuadrar la foto | En la foto |
| | Guardar; Cancelar | Pie |
| Ajustes | Tema (sistema, claro, oscuro) | Apariencia |
| | Correo; cambiar contraseña; cerrar sesión | Cuenta |
| | Eliminar cuenta (escribir `ELIMINAR`) | Final de Cuenta, en rojo |
| | Privacidad; descargar la app | Acerca de |

## Administración

| Página | Acción | Zona |
|---|---|---|
| Toda la zona | Resumen, Usuarios, Rutas, Dispositivos, Denuncias | Fila de pestañas bajo la cabecera |
| Usuarios | Buscar; ordenar | Sobre la tabla |
| | Abrir un usuario | Clic en la fila |
| Usuario | Editar datos; cambiar rol; enviar recuperación | En su sección |
| | Readmitir en la comunidad, si está suspendido | En su sección; la insignia «Suspendido», arriba |
| | Bloquear; eliminar usuario | Zona de riesgo, al final, en rojo |
| Rutas | Buscar; ordenar | Sobre la tabla |
| | Abrir una ruta | Clic en la fila |
| Ruta (admin) | Editar; borrar fotos | En su sección |
| | Eliminar ruta | Zona de riesgo, al final, en rojo |
| Denuncias | Retirar la publicación; suspender a la persona; desestimar | En cada denuncia; las dos primeras, con confirmación |
| Dispositivos | Dar de alta (serie y PIN) | Formulario encima de la tabla |
| | Cambiar PIN; liberar; eliminar | En su fila, en ⋯; eliminar y liberar con confirmación |

## Dónde iría lo que aún no existe

Ejemplos resueltos con las preguntas de `distribucion-web.md`. No son funciones aprobadas: sirven para comprobar el criterio.

| Si se añade… | Va en | Por qué |
|---|---|---|
| Exportar una ruta (GPX) | ⋯ del detalle de esa ruta | Se hace con una sola ruta |
| Borrar varias rutas | Rutas, con casillas al pasar el ratón y una barra de acciones sobre la lista | Se hace con varias rutas |
| Comparar dos rutas | Rutas, eligiendo dos filas; abre una página de comparación | Compara varias salidas |
| Compartir una ruta | ⋯ del detalle | Se hace con una sola ruta |
| Kilómetros o millas | Ajustes › Apariencia (o un grupo "Unidades") | Cambia toda la web y se toca una vez |
| Revisiones o aceite | La página de esa moto | Es de una moto |
| Rutas sin subir | Aviso fijo encima de la lista de Rutas | Es un estado de las rutas, y dura |
| Avisos por correo | Ajustes › Cuenta | Es de la cuenta |
| Ayuda o preguntas frecuentes | Pie y Ajustes › Acerca de | Es información |
| Exportar usuarios o rutas (admin) | Sobre la tabla, a la derecha | Se hace con la lista entera |
