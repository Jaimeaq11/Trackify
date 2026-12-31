# Comunidad: seguir a otros moteros y ver sus rutas

**Aprobado por Jaime el 30/12/2026**; los detalles se ajustarán al verlo en la app. No hay nada programado.
Plan de trabajo: [2026-12-30-comunidad.md](../plans/2026-12-30-comunidad.md).
Ya lleva los cambios que pidió ese día: sitios ocultos, cuenta pública o privada e inclinación máxima a elegir.
Lo marcado con *(propuesta)* lo he decidido yo al escribirlo y se puede cambiar.

## Qué se quiere

Que Trackify deje de ser solo individual: perfiles, seguidores y un feed con las rutas de la gente que sigues.

**Lo que no puede pasar:**

1. Que la app anime a picarse en una curva.
2. Que alguien descubra dónde vives o dónde duerme tu moto.
3. Que quede publicado a qué velocidad ibas.

**Fuera de esta versión:** rankings, récords entre usuarios, rutas visibles sin cuenta, mensajes privados, comentarios,
notificaciones y comunidad en la web.

## Las reglas

1. **Tú ves tu ruta entera; los demás, una versión recortada.**
2. **La velocidad no se enseña nunca**, ni como opción. El servidor no la manda, y tampoco lo que ayuda a calcularla: duración,
   horas, inclinación por punto y curvas.
3. **La inclinación máxima la enseña quien quiera.** Sale la de cada lado, **sin decir en qué curva fue**: con la curva se podría calcular la
   velocidad, y alguien podría ir a superarla.
4. **Ninguna ruta se publica sola**, tampoco las que ya existen.
5. **Cuenta privada o pública, como en Instagram.** Privada por defecto.
6. **Nadie entra sin querer.** Quien no se una a la comunidad no sale en el buscador y usa la app como hasta ahora.

### Cuenta privada o pública

| | Privada (por defecto) | Pública |
|---|---|---|
| Seguirte | Lo aceptas o lo rechazas | Al momento, sin aceptar |
| Ver tus publicaciones | Solo tus seguidores | Cualquiera que esté en la comunidad, te siga o no |

- "Cualquiera" es siempre alguien con cuenta y dentro de la comunidad: nada se ve desde fuera.
- Al pasar a pública se avisa de que se verá todo lo ya publicado, y las solicitudes pendientes quedan aceptadas *(propuesta)*.
- Al pasar a privada, los seguidores que tenías se quedan.

### Qué ve cada uno

"Con acceso" es un seguidor aceptado o, si tu cuenta es pública, cualquier miembro.

| Dato | Tú | Con acceso | Sin acceso |
|---|---|---|---|
| Nombre, @usuario, foto, país y descripción | Sí | Sí | Sí |
| Número de rutas y kilómetros totales, solo de lo publicado | Sí | Sí | Sí |
| Número de seguidores y seguidos | Sí | Sí | Sí |
| Lista de seguidores y seguidos | Sí | Sí | No |
| Nombre, descripción y fotos de la ruta publicada | Sí | Sí | No |
| Mapa | Entero | Sin tus sitios ocultos, de un solo color | No |
| Kilómetros | Exactos | Redondeados | No |
| Fecha | Con horas | Solo el día | No |
| Marca y modelo de la moto | Sí | Sí | No |
| Inclinación máxima de cada lado | Sí | Si la enseñas | No |
| Velocidad, duración, curvas, puntos y GPX | Sí | **Nunca** | **Nunca** |
| Correo y dispositivo | Sí | **Nunca** | **Nunca** |

Los kilómetros y el número de rutas son un dato del perfil, **sin lista que ordene a la gente**. Hoy la pestaña Perfil no los enseña (están en
Datos), así que hay que añadirlos. Cuentan solo las rutas publicadas *(propuesta)*, para no contar a otros cuánto sales en moto.

Los administradores siguen accediendo a todo para dar soporte y moderar, como ahora.

## Cómo se usa

### Entrar en la comunidad

La primera vez que se abre la pestaña se explica qué es y se piden: @usuario, confirmar que tienes 16 años o más, aceptar las normas
de uso y **marcar tu casa** para ocultarla (ver "Sitios ocultos"). Hasta entonces no se ve a nadie ni nadie te ve.

- **@usuario:** único, de 3 a 20 caracteres, con letras sin tilde, números, punto y guion bajo. Se guarda en minúsculas. No se
  permiten nombres como `admin`, `soporte` o `trackify`.
- **16 años** *(propuesta)*: es una declaración, no una comprobación real.
- Se puede salir desde Ajustes › Comunidad: se borran publicaciones, sitios ocultos, seguidores, seguidos y "me gusta". Tus rutas se quedan.

### Publicar una ruta

Desde el detalle de la ruta, en ⋯ › "Publicar ruta". Al guardar una ruta sale también el aviso "Ruta guardada" con "Publicar", que lleva
al mismo sitio.

```text
 ✕  Publicar ruta
 ┌──────────────────────────────┐
 │  mapa recortado              │   Así la verán los demás
 │  Cerca de tu casa, oculto    │
 └──────────────────────────────┘
 Vuelta por Berrocal
 28 dic · Yamaha MT-07 · 42 km
 [foto] [foto]

 Enseñar mi inclinación máxima   (● )
 Revisa que las fotos no enseñen tu casa, la matrícula o el velocímetro.

 [        Publicar ruta        ]
```

- La vista previa sale del servidor, con los mismos datos que recibirán los demás.
- El interruptor de la inclinación sale encendido la primera vez y luego recuerda lo último que elegiste *(propuesta)*: es lo que da vida al feed.
- Publicada, el menú cambia a "Dejar de publicar", que la quita al momento junto con sus "me gusta".
- Si luego cambias el nombre, la descripción o las fotos, la publicación también cambia.
- **Cambio respecto a lo hablado** *(propuesta)*: no se elige quién la ve en "Guardar ruta". Ahí la ruta puede estar aún sin subir, así que
  no se podría enseñar cómo queda recortada. Además, al terminar solo quieres guardar.

### El feed

```text
 Comunidad                 🔍  👥•
 ┌──────────────────────────────┐
 │ (foto) Pedro · @pedro      ⋯ │
 │  mapa recortado / fotos      │
 │  Subida a Berrocal           │
 │  28 dic · Honda CB500        │
 │  42 km      ← 35°   38° →    │
 │  ♡ 4                         │
 └──────────────────────────────┘
```

- Lo último publicado primero, sin algoritmo, de 20 en 20. Incluye tus publicaciones.
- No dice "hace 10 minutos", solo el día de la ruta: no hay que avisar de que acabas de volver o de que no estás en casa.
- Tocar la tarjeta abre la publicación, con el mapa y las fotos en grande y sin nada más que lo de la tabla.
- Solo salen las rutas de quien sigues. Las de una cuenta pública que no sigues se ven entrando en su perfil.
- Vacío: "Sigue a otros moteros para ver aquí sus rutas", con "Buscar" e "Invitar", que comparte el enlace de descarga.
- Sin conexión: mensaje y "Reintentar". Grabar y Rutas siguen funcionando igual.

### Seguir, bloquear y denunciar

- El buscador busca por @usuario o nombre desde 2 letras y enseña 20 resultados como mucho.
- **Seguir:** en una cuenta pública, Seguir → Siguiendo. En una privada, Seguir → Solicitado → Siguiendo: la otra persona acepta o rechaza,
  y el rechazo no se avisa. Se puede cancelar la solicitud, dejar de seguir y quitar a un seguidor.
- Las solicitudes pendientes ponen un punto en el icono y en la pestaña. No hay notificaciones en esta versión.
- **Bloquear:** os dejáis de seguir, se borran los "me gusta" entre los dos y ninguno puede encontrar al otro. No se avisa.
- **Denunciar** una publicación o una cuenta: motivo y un comentario opcional. A quien denuncia le desaparece esa publicación.
- **"Me gusta":** se ve cuántos hay. Quiénes son, solo lo ve el autor.

## Dónde va cada botón

La app pasa de cuatro a cinco pestañas, el máximo recomendado por Android: **Grabar, Rutas, Comunidad, Datos, Perfil**. Se sigue abriendo en
Grabar. En marcha, la comunidad no aparece en la pantalla de grabar.

| Acción | Sitio | Por qué |
|---|---|---|
| Ver el feed | Pestaña Comunidad | Son rutas de otros; en Rutas se mezclarían con las tuyas |
| Buscar moteros; ver solicitudes | Arriba a la derecha en Comunidad | Afectan a toda la pestaña |
| Publicar o dejar de publicar | ⋯ del detalle de tu ruta | Se hace con una ruta concreta |
| "Me gusta" | En la publicación | Va pegado a lo que afecta |
| Denunciar publicación | ⋯ de la publicación | Igual |
| Seguir | Botón en el perfil de esa persona | Es su acción principal |
| Bloquear o denunciar a alguien | ⋯ de su perfil | Uso ocasional |
| Tus rutas publicadas, kilómetros, seguidores y seguidos | Perfil, bajo tu nombre | Dice quién eres |
| Cambiar @usuario | Editar perfil | Igual |
| Cuenta privada o pública; sitios ocultos; personas bloqueadas; salir de la comunidad | Ajustes › Comunidad (pantalla nueva) | Se tocan de vez en cuando y van juntas |
| Normas de uso | Ajustes › Acerca de | Es información |

Al implementarlo hay que actualizar `mapa.md`, `distribucion.md` y `mapa-web.md`.

## Sitios ocultos

Como en Strava: marcas tu casa y los demás no ven la ruta cerca de ella. **Si acabas en un bar o un mirador, eso sí se ve.**

- Se marca en el mapa o con "Usar mi ubicación actual". La app propone el sitio desde el que más sales *(propuesta)*.
- **Cuánto ocultar lo elige cada uno:** 1,5 km por defecto y 500 m como mínimo. Máximo, 3 km *(propuesta)*.
- Se pueden añadir más, por ejemplo la casa de un amigo o de la familia. La app no pregunta por ellos en cada ruta.
- Se guardan en tu cuenta, para que valgan en cualquier móvil. **Solo los ves tú**: a los demás no se les manda nunca.
- Se puede entrar sin marcar ninguno, pero avisa: "Se verá dónde empiezan y acaban tus rutas". La vista previa también lo dice.
- Se oculta **todo lo que pase por ahí**, también a mitad de la ruta. Tú sigues viendo tu ruta entera.
- Si quedan menos de 2 km visibles o la ruta no tiene GPS, se publica sin mapa.

**El centro no es tu casa exacta.** Con varias rutas cortadas a la misma distancia se podría calcular el centro del círculo. Por eso el servidor lo
desplaza al azar, hasta un 30 % de la distancia elegida, y lo guarda: si cambiara en cada ruta, comparándolas se acabaría sacando. Solo se vuelve a
sortear si cambias la distancia. Con
1,5 km, tu casa queda siempre a más de 1 km del borde; con 500 m, a unos 350 m.

**Si cambias algo con rutas ya publicadas:**

- Añadir un sitio u ocultar más distancia: se recalculan todos los mapas publicados.
- Quitar un sitio u ocultar menos: solo vale para lo que publiques después. Así, borrar tu casa antigua no la destapa.
  Para poder cumplirlo, el servidor conserva el sitio borrado mientras tengas alguna ruta publicada.

**Lo que no garantiza:**

- En un pueblo pequeño protege poco, y quien te conozca puede imaginárselo.
- Si sales de casa de un amigo y no la has marcado, tu ruta enseña dónde vive, aunque él la tenga oculta en su cuenta.
- No evita que se vea en una foto o que lo escribas en la descripción.

### Fotos

Las que se suben desde la app pierden la ubicación al comprimirse. **Las rutas con fotos subidas desde la web pueden conservarla**, porque el
servidor guarda el archivo original. Hay que arreglarlo antes de publicar nada:

- El servidor quita los datos ocultos de cada foto al recibirla (JPG, PNG y WEBP), respetando el giro.
- También limpia las fotos que ya tuviera la ruta antes de publicarla. Si una no se puede limpiar, no se publica y se dice cuál es.

Las fotos están en un almacén con enlaces públicos imposibles de adivinar. Quien ya tenga el enlace de una foto podrá abrirla aunque dejes de
publicar la ruta, hasta que la borres. Se acepta en esta versión y se explica en la privacidad.

## Cómo se construye

| Opción | A favor | En contra |
|---|---|---|
| Marcar la ruta como publicada y ocultar datos en las llamadas de ahora | Poco código | Un despiste enseña la velocidad o tu casa |
| **Publicación aparte, con sus propias llamadas (elegida)** | Las rutas privadas no se tocan; solo sale lo que se añade a propósito | Alguna tabla más |
| Usar un servicio externo de redes sociales | Trae feed y seguidores hechos | Coste, datos fuera y menos trabajo propio para el TFG |

Las llamadas actuales de rutas siguen siendo **solo del dueño**. La comunidad va aparte y nunca devuelve `Usuario`, `Ruta` ni `Datos`, sino
objetos propios con los campos de la tabla de arriba.

### Base de datos

| Tabla | Guarda |
|---|---|
| `usuarios` (columnas nuevas, opcionales) | `nombre_usuario` (único), fecha de entrada, versión de las normas aceptada, si está suspendido de la comunidad y si la cuenta es pública (por defecto, no) |
| `publicacion` | Ruta (única), autor, fecha de publicación, trazada recortada y si enseña la inclinación |
| `sitio_oculto` | Usuario, nombre, punto real, centro desplazado y distancia. El centro desplazado **nunca sale del servidor**; el resto, solo para su dueño |
| `seguimiento` | Seguidor, seguido, estado (pendiente o aceptado) y fecha. Pareja única |
| `me_gusta` | Publicación y usuario. Pareja única |
| `bloqueo` | Quién bloquea y a quién. Pareja única |
| `denuncia` | Quién, contra qué, motivo, comentario, copia del texto denunciado, estado y fecha |

- **Activar el RLS a mano en las seis tablas nuevas.**
- Al borrar una ruta se borra su publicación. Al borrar la cuenta se borra todo lo suyo; las denuncias que hizo se quedan sin su nombre.
- La trazada recortada lleva unos 300 puntos sin inclinación. La de 60 del listado se queda corta para un mapa grande.

### Llamadas de la app

Todas bajo `/api/comunidad`, con el token de siempre:

- `GET /` (si estás dentro y solicitudes pendientes), `POST /entrar`, `DELETE /salir`, `PUT /nombre-usuario`, `PUT /normas`
- `PUT /privacidad` (cuenta pública o privada)
- `GET` y `POST /sitios-ocultos`, `PUT` y `DELETE /sitios-ocultos/{id}`
- `GET /feed?antesDe=`, `GET /publicaciones/{id}`
- `GET /rutas/{id}/vista-previa`, `GET`, `PUT` y `DELETE /rutas/{id}/publicacion`
- `GET` (solo el autor), `PUT` y `DELETE /publicaciones/{id}/me-gusta`
- `GET /usuarios?buscar=`, `GET /usuarios/{nombre}`, y sus `/publicaciones`, `/seguidores` y `/seguidos`
- `PUT` y `DELETE /usuarios/{nombre}/seguir`, `DELETE /seguidores/{nombre}`
- `GET /solicitudes`, `PUT` y `DELETE /solicitudes/{nombre}`
- `GET /bloqueados`, `PUT` y `DELETE /usuarios/{nombre}/bloquear`
- `POST /denuncias`

**Permisos:** un único servicio decide si A puede ver algo de B, y todas las llamadas pasan por él. Comprueba que los dos estén en la comunidad y
activos, que no haya bloqueo y que B tenga la cuenta pública o A sea seguidor aceptado. Si no puede ver la publicación, la respuesta es "no existe" (404).
Repetir una acción, como dar "me gusta" dos veces, no falla ni duplica.

### Moderación

- Pestaña **Denuncias** en `/admin`: ver lo denunciado y retirarlo, suspender de la comunidad, bloquear la cuenta o desestimar.
- Correo a los administradores con cada denuncia. Nada se retira solo, para que no se pueda tumbar a alguien denunciándolo en grupo.
- Página pública `/normas`, separada de la privacidad: qué no se puede publicar, que no es una competición, que cada uno responde de cómo
  conduce y qué pasa si se incumple. Si cambian, se vuelven a aceptar.

Aceptar las normas deja clara la postura de la app, pero **no elimina toda la responsabilidad legal**. Conviene que las lea alguien que
sepa antes de abrirlo al público.

## Play Store y privacidad

Sin permisos nuevos de Android. Antes de publicarlo en Play:

- [Contenido de usuarios](https://support.google.com/googleplay/android-developer/answer/9876937?hl=en): normas aceptadas antes de
  publicar, denunciar, bloquear y moderar. Todo está en este diseño.
- Volver a rellenar seguridad de los datos, clasificación por edad y público objetivo.
- Reescribir la política de privacidad, incluido que se guarda dónde está tu casa si la marcas: hoy dice "tus rutas no son públicas" y que solo las ves tú.
- Edad: en España son 14 años y se tramita subirla a 16 para redes sociales. **Sin confirmar si está aprobada**; puede exigir comprobar
  la edad de verdad. Mirarlo antes de abrirlo.

## Orden de trabajo

En una rama `feature/comunidad`, sin publicar la app hasta terminar los cinco pasos:

1. **Protección:** limpiar fotos, sitios ocultos y trazada recortada.
2. **Servidor:** tablas, permisos, seguir, publicar, feed, "me gusta", bloquear y denunciar.
3. **Normas, privacidad y Denuncias** en la web.
4. **App:** entrar, sitios ocultos, cuenta pública o privada, publicar, feed, buscador, perfiles y solicitudes.
5. **Prueba** con dos o tres cuentas de amigos antes de abrirlo a más gente.

**Si sale bien:** comunidad en la web, comentarios y notificaciones. **Más adelante:** quedadas y guardar rutas de otros para hacerlas.

## Cómo se comprueba

- **Nada privado se escapa:** un test revisa todas las respuestas de la comunidad y falla si aparece velocidad, duración, hora, correo,
  serie del dispositivo o un punto dentro de un sitio oculto.
- **Permisos:** cada llamada probada con cuenta pública y privada, como dueño, seguidor, solicitud pendiente, desconocido, bloqueado, suspendido y sin entrar.
- **Recorte:** ruta circular, que pasa por casa a mitad, corta, sin GPS y con huecos; acabar en un bar se ve; añadir, ampliar,
  reducir y quitar un sitio con rutas ya publicadas.
- **Fotos:** JPG, PNG y WEBP con ubicación salen sin ella y del derecho.
- **Borrados:** ruta, cuenta y salir de la comunidad no dejan restos.
- **App antigua:** la `v1.7` sigue grabando, guardando y listando igual.
- **En el Xiaomi:** claro, oscuro, letra al 130 %, sin conexión y feed vacío.
