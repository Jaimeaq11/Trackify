# Mapa de la app: el sitio de cada botón

Cada acción tiene **un solo sitio**. Antes de añadir, mover o quitar un botón, un ajuste o un dato, búscalo aquí; al
terminar, actualiza la fila en el mismo commit. La app sigue este mapa; la web tiene el suyo en `diseno-web-trackify/references/mapa-web.md` (diseño aprobado, todavía sin implementar).

Zonas: **abajo** (botón principal fijo), **arriba** (barra superior), **⋯** (menú arriba a la derecha), **en su sección**
(pegado a lo que afecta).

## Pantallas con pestaña

| Pantalla | Acción | Zona |
|---|---|---|
| Grabar, antes de salir | Elegir Móvil o Dispositivo | En su sección, encima del botón |
| | Ver dónde estás (el móvil o el dispositivo, según lo elegido); con Móvil, activar la ubicación si falta | Mapa de arriba; el botón «Activar», en el sitio del mapa |
| | Vincular dispositivo, si se elige y no hay ninguno | Entre el selector y el botón; lleva a Perfil |
| | Iniciar ruta, o Conectar dispositivo | Abajo |
| | Ver cómo va la conexión, cancelarla o reintentar | Pop up al pulsar «Conectar dispositivo» |
| | Ver que busca ubicación, empezar sin GPS, activar la ubicación o cancelar | Pop up al pulsar «Iniciar ruta», si aún no hay señal |
| | Quitar el ahorro de batería, o empezar igualmente | Pop up al pulsar «Iniciar ruta», si está puesto; si ya eligió empezar igualmente, una línea encima del botón con «Arreglar». También en Ajustes › Permisos y batería |
| | Calibrar el dispositivo, si está conectado y sin calibrar | Entre el selector y el botón, una línea con «Calibrar» |
| | Saber que el dispositivo está conectado (icono de Bluetooth) | Delante de «Dispositivo conectado», bajo el título |
| Grabar, en marcha | Finalizar ruta | Abajo |
| | Descartar una ruta de menos de 30 s, seguramente empezada sin querer | Pregunta al pulsar «Finalizar ruta» |
| | Saber si el dispositivo sigue conectado (icono azul o gris; «Reconectando…») | Arriba, junto al tiempo, sin pop up ni botones |
| | Saber que no hay señal GPS («Esperando señal GPS…») o que la ubicación está apagada | Arriba, junto al tiempo, sin pop up |
| | Minimizar la ruta | Flecha arriba a la izquierda |
| Notificación (también con el móvil bloqueado) | Ver el estado y el tiempo total; en una parada, además el tiempo en marcha | Fija mientras se graba |
| | Saber que no hay que cerrar la app y que la pantalla se puede apagar | En la misma notificación |
| | Saber que la grabación se ha parado por cerrar la app | Otra notificación; al tocarla, la ruta sigue |
| | Saber que la ruta lleva 3 min sin GPS («Sin señal GPS desde las 18:22») y qué hacer | Otra notificación, con sonido una vez; se quita sola al volver la señal |
| | Añadir la moto, si no tiene ninguna | Otra notificación, una sola vez, al día siguiente del registro por la tarde |
| | Volver a la app | Tocarla |
| Aviso al guardar una ruta ya subida | Publicarla, si está en la comunidad; si no, verla | Acción del aviso de abajo («Publicar» o «Ver ruta») |
| Pestañita (ruta minimizada) | Volver a la ruta | Flecha a la izquierda |
| | Descartar la ruta | Papelera a la derecha, con confirmación |
| Rutas | Buscar; filtrar y ordenar | Arriba (el filtro abre una hoja) |
| | Saber con qué se grabó (icono de móvil o de chip) y, si hay rutas de más de una moto, con cuál | En la tarjeta, junto a la fecha |
| | Abrir una ruta | Tocar la tarjeta |
| | Saber que hay rutas sin subir y subirlas ya | Aviso fijo encima de la lista, con «Subir» |
| | Ver cuáles son y borrar alguna | Tocar ese aviso (abre una hoja); papelera en cada una, con confirmación |
| | Recargar | Deslizar hacia abajo |
| Comunidad | Buscar moteros; solicitudes, con un punto si hay alguna (también en la pestaña) | Arriba, iconos |
| | Abrir una ruta; abrir el perfil de quien la publica | Tocar la tarjeta; tocar su nombre |
| | Me gusta | Corazón, abajo a la derecha de la tarjeta |
| | Denunciar una ruta | ⋯ de la tarjeta (abre una hoja) |
| | Recargar; ver más | Deslizar hacia abajo; sola al llegar al final |
| | Entrar en la comunidad, buscar moteros o invitar a un amigo | En el centro, si no ha entrado o si aún no hay rutas |
| Datos | Cambiar entre Resumen y Récords | Arriba del todo |
| | Elegir periodo (cada apartado, el suyo) | Arriba, bajo el selector |
| | Abrir la ruta de un récord | Tocar el lado de la inclinación, con el nombre de la ruta en azul, o la fila del récord. Velocidad máxima e inclinación abren el mapa en el punto donde se hicieron; las otras dos, el detalle |
| Perfil | Editar perfil; Ajustes | Arriba, iconos |
| | Ver su @usuario, rutas publicadas, km, seguidores y seguidos, si está en la comunidad | Bajo la foto; tocar la cifra abre la lista |
| | Abrir una moto | Tocar la tarjeta |
| | Añadir moto | Al final de Mis motos |

## Pantallas que se abren desde otra

| Pantalla | Acción | Zona |
|---|---|---|
| Guardar ruta | Seguir grabando | Arriba a la izquierda |
| | Cambiar el nombre | Arriba, haciendo de título, con línea azul y lápiz |
| | Moto (si hay varias y se graba con el móvil), descripción y fotos | Una fila para cada cosa, en la tarjeta de debajo de los datos |
| | Guardar ruta | Abajo |
| | Ver cómo va la subida de la ruta y las fotos; si tarda más de 10 s, «Subir más tarde» | Pop up al pulsar «Guardar ruta» |
| | Descartar ruta | Debajo de Guardar, en rojo |
| Detalle de ruta | Ampliar el mapa; abrir una foto | Tocarlos |
| | Añadir la moto, si la ruta no tiene y la cuenta tampoco | Tarjeta bajo el título, con «Añadir» y ✕ (no vuelve). Nunca al iniciar una ruta |
| | Saber cuántas curvas hay y las tres más inclinadas | Tarjeta «Curvas», bajo la inclinación máxima |
| | Ver todas las curvas con su velocidad y kilómetro, de la más inclinada a la menos | «Ver todas las curvas», en esa tarjeta (abre una hoja) |
| | Ir a una curva | Tocarla en la tarjeta o en la hoja: abre el mapa grande en ella |
| | Añadir fotos | En Fotos |
| | Publicar la ruta en la comunidad (si no ha entrado, le lleva a entrar) o dejar de publicarla, con confirmación | ⋯, lo primero |
| | Compartir una imagen con la trazada y los datos; exportar el GPX, con aviso la primera vez de que lleva el recorrido exacto | ⋯, encima de Editar |
| | Elegir la imagen sin fondo o con fondo, verla, compartirla o guardarla en la galería | Hoja que abre «Compartir imagen» |
| | Editar; eliminar | ⋯ |
| Mapa ampliado | Centrar la ruta | Botón redondo, abajo a la derecha |
| | Ver la velocidad, la inclinación y el kilómetro de un punto | Tocarlo en la trazada; se quita tocando fuera |
| Visor de fotos | Eliminar foto | Arriba a la derecha |
| Moto | Vincular, calibrar (lo conecta si hace falta) o desvincular el dispositivo | En Dispositivo |
| | Editar; eliminar | ⋯ |
| Vincular dispositivo | Elegir dispositivo | Tocar su tarjeta |
| | Buscar de nuevo | Abajo |
| Calibrar | El paso que toca | Abajo |
| | Cómo poner la moto (dibujo animado, visto desde atrás) | Entre las instrucciones y el botón |
| Editar perfil, ruta o moto | Cerrar sin guardar | ✕ arriba a la izquierda |
| | Marca y modelo, con sugerencias | En su campo (también en la bienvenida) |
| | Añadir moto, en Editar ruta y sin ninguna moto | En el campo Moto |
| | Cambiar foto | En la foto |
| | Guardar | Abajo |
| | Cambiar el @usuario, solo si está en la comunidad | Editar perfil, debajo del nombre |
| Publicar ruta | Ver cómo la verán los demás | Todo el contenido, encima del botón |
| | Saber que se ve dónde empieza y acaba, si no hay sitios ocultos | Tarjeta bajo el mapa, con «Ocultarla» |
| | Enseñar o no la inclinación máxima (se recuerda) | Interruptor, al final |
| | Publicar ruta | Abajo; ✕ para cerrar |
| Entrar en la comunidad | Qué es, @usuario, 16 años y normas, y ocultar la casa | Un paso cada uno; se abre desde la pestaña Comunidad, al ir a publicar o en Ajustes › Comunidad |
| | Seguir; dejar la casa para otro momento («Ahora no») | Abajo |
| Perfil de otro | Seguir; dejar de seguir o cancelar la solicitud, con confirmación | Botón bajo sus cifras |
| | Bloquear, con confirmación; denunciar | ⋯ arriba a la derecha |
| | Ver sus seguidores y seguidos, si se pueden ver sus rutas | Tocar la cifra |
| Ruta publicada | Me gusta; ver a quién le gusta, solo en las propias | Bajo la descripción |
| | Denunciar | ⋯ arriba a la derecha, solo en las de otros |
| | Abrir una foto | Tocarla (sin papelera) |
| Lista de personas | Aceptar o rechazar una solicitud; quitar a un seguidor propio, con confirmación | En su fila |
| | Abrir su perfil | Tocar la fila |
| Hoja de denuncia | Elegir el motivo, contar más y enviar | Enviar, abajo |
| Sitios ocultos | Editar un sitio; eliminarlo | Tocar su fila; papelera, con confirmación |
| | Añadir sitio | Abajo |
| Ocultar un sitio | Elegir el sitio | Mover el mapa: lo elegido es el centro. «Usar mi ubicación actual», dentro del mapa |
| | Cuánto ocultar alrededor; nombre | Bajo el mapa |
| | Guardar sitio | Abajo; ✕ para cerrar |
| Recortar foto | Girar | Arriba a la derecha |
| | Usar foto | Abajo |

## Ajustes

| Grupo | Dentro |
|---|---|
| Apariencia | Modo oscuro |
| Grabación | Mantener la pantalla encendida · Permisos y batería, con su estado |
| Cuenta y aplicación › Comunidad (pantalla) | Cuenta pública, avisando antes · Sitios ocultos · Personas bloqueadas, con «Desbloquear» · Salir de la comunidad, en rojo |
| Cuenta y aplicación › Cuenta (pantalla) | Correo · Cambiar contraseña · Cerrar sesión · Eliminar cuenta |
| Cuenta y aplicación › Acerca de (pantalla) | Versión, que también se ve en la fila · Política de privacidad · Normas de uso |

## Entrada

| Pantalla | Acción | Zona |
|---|---|---|
| Iniciar sesión | Iniciar sesión; Continuar con Google debajo | Abajo |
| | ¿Has olvidado la contraseña? | Bajo el campo de contraseña |
| | Crear cuenta | Al final, como texto |
| Crear cuenta | Crear cuenta; Continuar con Google debajo | Abajo |
| Bienvenida | Nombre, moto, foto, país y descripción, todo opcional | Un paso cada uno |
| | Permitir ubicación y notificaciones, y quitar el ahorro de batería | Último paso, cada uno con su motivo; también se puede dejar |
| | Continuar | Abajo |
| | Volver; Saltar | Arriba, a izquierda y derecha |

## Dónde iría lo que aún no existe

Ejemplos resueltos con las preguntas de `distribucion.md`. No son funciones aprobadas: sirven para comprobar el criterio.

| Si se añade… | Va en | Por qué |
|---|---|---|
| Borrar varias rutas | Rutas, manteniendo pulsada una fila | Se hace con varias rutas |
| Kilómetros o millas | Ajustes, en un grupo "Unidades" | Cambia toda la app y se toca una vez |
| Aviso sonoro al pasar de unos grados | Ajustes › Grabación | Se configura una vez; en marcha no se toca |
| Comparar dos motos | Datos | Compara varias salidas |
| Revisiones o aceite | La pantalla de esa moto | Es de una moto |
| Batería o versión del dispositivo | Moto › Dispositivo; en Grabar, solo si impide salir | Es del aparato |
| Ayuda | Ajustes › Acerca de | Es información de la app |
