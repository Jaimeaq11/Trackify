# Trackify como red social de rutas

Diseño del 31/12/2026, **aprobado por Jaime ese mismo día**. No hay nada programado; el plan está en [2026-12-31-red-social.md](../plans/2026-12-31-red-social.md).
Después Jaime quitó la tarjeta "Tu mes" que iba encima de las rutas en Inicio: repetía lo que ya tiene su pestaña.
Lo marcado con **[propuesta]** lo propuso Claude y entra en lo aprobado.

Cambia partes de `2026-12-30-comunidad-design.md` (dónde está cada cosa y cómo se publica). Sus reglas de privacidad siguen igual.

## Qué se quiere y por qué

Ahora la app es una grabadora de rutas con una pestaña de comunidad. Jaime la quiere al revés, como Hevy: **una red social de rutas en
moto, y grabar es la herramienta que la alimenta**. Pero sin que lo propio (rutas, datos y resúmenes) quede escondido en un rincón.

**Objetivos**
- Al abrir la app se ven las rutas de la gente que sigues.
- Tus rutas y tus datos están a un toque como mucho.
- El perfil se lee como en Instagram: quién eres y tus cifras arriba; lo que has publicado, debajo.
- Las rutas se publican al guardarlas, salvo que se marquen como privadas.
- Quien solo quiera grabar puede hacerlo sin entrar en la comunidad y sin que la app parezca vacía.

**Fuera de este cambio:** comentarios, campana de avisos, Descubrir, notificaciones y la
comunidad en la web. Van después (ver "Orden").

**Sería un fracaso si…**
- alguien publica dónde vive sin darse cuenta;
- empezar a grabar cuesta más que ahora, sin contar el toque en la pestaña;
- quien no sigue a nadie abre la app y ve una pantalla vacía;
- se cuela la velocidad, la duración o un ranking.

## Enfoques

| | A favor | En contra |
|---|---|---|
| **A. Cinco pestañas: Inicio, Rutas, Grabar, Datos y Perfil** (elegido por Jaime) | Lo social abre la app y lo propio conserva dos pestañas enteras | Más pestañas que Hevy; el perfil y Rutas enseñan en parte lo mismo |
| B. Tres pestañas, como Hevy: Inicio, Grabar y Perfil | Lo más simple y lo más parecido | Rutas y Datos acaban dentro de Perfil: el rincón que Jaime no quiere |
| C. Dejarlo como está | Sin trabajo | La comunidad sigue siendo un añadido |

## Cómo lo hacen otras

Mirado el 31/12/2026. Instagram, TikTok y Hevy, en el Xiaomi (solo mirando); Strava, Komoot y REVER, en sus páginas de ayuda y en prensa.

| | Quién ve cada cosa | Por defecto | Cuenta privada |
|---|---|---|---|
| **Hevy** | Fila "Visibility · Everyone ›" al guardar; abre una hoja: Everyone / Only me | Everyone; se cambia en Ajustes | Interruptor; nace pública |
| **Strava** | Fila "Visibility": Everyone / Followers / Only You | Everyone; se cambia en Ajustes | No es un interruptor: el perfil tiene sus propios niveles |
| **TikTok** | "Who can view this post": Everyone / Friends / Only you. Con la cuenta privada, "Followers" sustituye a "Everyone" | No comprobado | Interruptor; privada de 13 a 15 años |
| **Instagram** | Lo decide la cuenta entera | Lo de la cuenta | Interruptor, y candado junto al nombre; privada en menores |
| **Komoot** | Only you / Close friends / All followers / Anyone | Only you | Interruptor |
| **REVER** (motos) | Público / amigos / privado | No comprobado | Sí |

**En común, y es lo que se copia:**
1. **En ninguna he visto un interruptor de "privado" en cada publicación.** Es una fila que dice quién la ve y, al tocarla, se elige. Los interruptores son para la
   cuenta entera.
2. Lo que sale elegido se cambia en Ajustes y **no afecta a lo ya guardado**.
3. Se puede cambiar después, editando la publicación.
4. **El principio y el final del mapa se ocultan.** Strava quita los primeros y últimos 200 m a las cuentas nuevas sin preguntar, y además deja ocultar una dirección.
5. Crear va **en el centro de la barra** (TikTok, Strava, Hevy), y la app se abre en el feed. En TikTok, además, destacado.
6. Strava pone **tu resumen de la semana encima del feed**. No se copia: aquí tus números tienen su propia pestaña, Datos.
7. El candado marca **lo privado**, no lo público: en Instagram junto al nombre y en TikTok en la pestaña de tus vídeos privados.
8. Al escribir el usuario, Instagram gira una rueda dentro del campo y no deja confirmar hasta que está libre.

**No comprobado:** la pantalla de publicar de TikTok y la de Instagram, y a dónde lleva cada una al terminar de guardar.

## Las cinco pestañas

```
 Inicio     Rutas     Grabar     Datos     Perfil
 compartir  para ti   alimenta   para ti   compartir
                      las dos
```

- **La app se abre en Inicio.** Si hay una ruta en marcha o sin guardar, se abre en Grabar, como ahora.
- "Comunidad" deja de ser una pestaña. Se sigue hablando de "entrar en la comunidad" y Ajustes › Comunidad se queda.
- El punto rojo de las solicitudes pasa a Inicio.
- Al minimizar una ruta se vuelve a la última pestaña usada; si no hay ninguna, a Inicio. La pestañita de la ruta sigue igual.
- **Coste:** para grabar hay que tocar la pestaña al abrir la app; ahora se abre ahí. Va en el centro y destacada, como el "+" de TikTok.

### Inicio

```
 Trackify                    🔍  👤•
 ┌──────────────────────────────────┐
 │ (foto) Ana   @ana                │
 │ [ recorrido ]        [ foto ]    │
 │ Vuelta por la sierra             │
 │ 27 dic · Yamaha MT-07            │
 │ 84 km    ← 31°  28° →        ♡ 5 │
 └──────────────────────────────────┘
```

- **Las rutas** de quien sigues y las tuyas publicadas, la última publicada primero. La tarjeta es la que ya hay.
- **Arriba, buscar gente y solicitudes.** La campana vendrá después y ocupará el sitio de solicitudes.

| Situación | Qué sale |
|---|---|
| Dentro y no hay nada que enseñar | "Aquí verás las rutas de otros", Buscar moteros e Invitar a un amigo |
| Fuera de la comunidad | Invitación a entrar y **[propuesta]** tus tres últimas rutas, con "Ver todas". Sin buscador ni solicitudes |
| Normas cambiadas o cuenta suspendida | El aviso que ya hay |
| Sin conexión | "No se pudo cargar" y Reintentar. Si ya había rutas en pantalla, se quedan |

### Rutas

Igual que ahora, con todas las tuyas, el buscador y los filtros. Lo único nuevo: **un candado pequeño junto a la fecha en las que solo ves tú**.
Solo le sale a quien está en la comunidad; para los demás serían todas.

### Grabar

Igual que ahora.

### Datos

Igual que ahora: Resumen y Récords.

### Perfil

```
 @jaime                      ✎  ⚙
  (foto)    12       34       28
            Rutas  Seguidores Seguidos
 Nombre · País
 Descripción
 Mis motos                 + Añadir
 [ moto ]
 Publicadas
 [ tarjeta de ruta ]
 [ tarjeta de ruta ]
```

- Con la cuenta privada, candado junto al @usuario, como en Instagram.
- Las cifras van **al lado de la foto**. "Rutas" cuenta las publicadas, que son las que salen debajo; al tocarla baja hasta ellas.
  Seguidores y seguidos abren su lista.
- **Los kilómetros salen de esa fila** (ahora son cuatro cifras): los tuyos están en Datos. Tampoco salen en el perfil de otro.
- **Publicadas** usa la misma tarjeta que Inicio. Si no hay ninguna, dice cómo publicar.
- **Quien no está en la comunidad** ve "Perfil" como título, su foto, nombre, descripción y motos. Sin cifras ni Publicadas.
- **El perfil de otro** tiene la misma cabecera, con Seguir, y sus rutas publicadas. **[propuesta]** Sus motos no salen de momento: en la foto
  se puede ver la matrícula.

## Quién ve cada ruta

**La ruta se publica por defecto** (decidido por Jaime). En vez del interruptor "Ruta privada", la fila y la hoja de Hevy, una fila más junto a la moto, la
descripción y las fotos de Guardar ruta:

```
 Guardar ruta                    Al tocar la fila

 🏍 Yamaha MT-07         ›        Visibilidad
 ≡  Añadir descripción   ›       ┌──────────────────────────────┐
 ▣  Añadir fotos         ›       │ Seguidores                 ✓ │
 ◉  Visibilidad                  │ La verán quienes te siguen.  │
           Seguidores    ›       ├──────────────────────────────┤
                                 │ Solo yo                      │
 [      Guardar ruta     ]       │ No la verá nadie más.        │
                                 └──────────────────────────────┘
                                 Enseñar la inclinación      (●)
                                 Cambiar lo que sale por defecto ›
```

- **Dos opciones.** La primera depende de la cuenta, como en TikTok: "Seguidores" si es privada y "Todos" si es pública. La segunda, siempre "Solo yo".
- **"Enseñar la inclinación"** va en la misma hoja, como los datos que Hevy deja enseñar o no. Con "Solo yo" no sale.
- **En Ajustes › Comunidad, "Visibilidad de las rutas nuevas".** Cambiarla no toca las ya guardadas.
- **Para cambiarla después,** la misma fila en Editar ruta. Sustituye a "Publicar ruta" y "Dejar de publicar" del ⋯. Al pasar a "Solo yo" avisa de que se
  pierden los "me gusta".
- **La pantalla de publicar con vista previa desaparece:** Hevy tampoco la tiene. Cómo queda se ve en tu perfil.
- La fila solo le sale a quien está en la comunidad. Las rutas de los demás no las ve nadie, como ahora.
- **Las rutas guardadas antes de entrar o antes de este cambio siguen en "Solo yo".** Nunca se publican solas.

**Tu casa, como en Strava**
- **A toda ruta publicada se le quitan del mapa los primeros y los últimos 200 m**, sin preguntar nada. Protege también cuando sales de casa de otro. Se miden en
  línea recta desde cada punta, no por metros recorridos: parado en la puerta, el GPS baila y se gastarían sin salir de casa (cambiado al escribir el plan).
- Encima de eso siguen los sitios ocultos (1,5 km por defecto), que se ofrecen al entrar en la comunidad.
- **También se oculta si la ruta vuelve a pasar a menos de 200 m de la salida o de la llegada** (volver a por algo, o no parar la grabación al llegar), y un primer o último punto
  suelto del GPS, a más de 200 m del siguiente, no cuenta como salida ni llegada. Sin esto se vería la puerta (31/12/2026, al programarlo).
- 200 m esconden el portal, no el barrio: para eso hay que marcar la casa.
- **Lo tapado no tiene la casa en el centro** (31/12/2026, al revisarlo): con un corte a 200 m justos bastaba una ruta que saliera y volviera a casa para calcular la puerta. Se tapan
  siempre al menos 200 m alrededor, con el centro desplazado de 75 a 130 m; el desvío es siempre el mismo en cada sitio y distinto para cada persona.
- Tú sigues viendo tu ruta entera. Solo cambia lo que ven los demás.

**Al terminar de guardar** **[propuesta]** se va a donde está la ruta: a Inicio si se ha publicado y a Rutas si no. Ahora se queda en Grabar.

**Sin conexión:**
- La ruta se queda en el móvil, como ahora, junto con lo elegido, y se publica sola después de subir la ruta y sus fotos.
- Si falla la red, se reintenta. Publicar dos veces la misma ruta no la duplica.
- Si el servidor no deja publicarla (has salido de la comunidad, por ejemplo), la ruta queda guardada en "Solo yo" y Rutas lo avisa.
- Mientras espera, el aviso de Rutas dice "Se subirá y se publicará sola con internet".

## Crear la cuenta **[propuesta]**

Un paso nuevo en la bienvenida, después de la descripción y antes de los permisos: **"¿Quieres compartir tus rutas?"**. "Elegir mi @usuario" abre la
entrada a la comunidad que ya existe (@usuario, cuenta pública o privada, 16 años, normas y ocultar la casa) y al terminar sigue la bienvenida. "Ahora no" pasa de largo.

A quien ya tiene cuenta, o la crea en la web, le sale la invitación en Inicio.

### Cuenta privada o pública

**Decidido por Jaime: nace privada, se pregunta al entrar y se cambia en Ajustes.**

Debajo del @usuario, en la misma pantalla, el mismo interruptor que ya hay en Ajustes › Comunidad, **apagado**:

```
 Cuenta pública                              ( )
 Solo quien tú aceptes verá lo que publicas
```

- Al encenderlo, el texto pasa a "Cualquiera de la comunidad ve lo que publicas". No pide confirmación: todavía no hay nada publicado.
- Va al entrar en la comunidad y no en la bienvenida general: a quien dice "Ahora no" no le afecta.
- **Va en contra de las referencias, a propósito.** Hevy, Strava, TikTok e Instagram nacen públicas para los adultos; Instagram y TikTok, privadas para menores.
  El motivo principal es que una ruta dice por dónde te mueves; además, aquí solo se marca "16 años o más" y no se sabe quién es menor. Komoot sí nace en "Only you".
- **Preguntarlo tiene precedente:** Instagram lo preguntaba a los jóvenes al registrarse y en 2021 pasó a ponerles la privada directamente; en sus pruebas,
  8 de cada 10 la dejaron así. En Strava no he encontrado que lo pregunte.
- **Lo que cuesta:** hay que aceptar a cada seguidor, así que el feed tarda más en llenarse. Por eso las solicitudes van arriba en Inicio. Si al probarlo con
  amigos se queda vacío, se revisa.

### Elegir el @usuario

**Decidido por Jaime: no puede repetirse y se comprueba mientras se escribe.**

Como en Instagram: una rueda dentro del campo mientras comprueba y el botón apagado hasta que está libre.

```
 @jaime_mt     (rueda)
 @jaime_mt     ✓ Está libre
 @jaime        ✕ Ya está cogido, prueba con otro
 @ja           Al menos 3 caracteres
```

- Se pregunta al servidor al dejar de escribir un momento (unos 0,4 s), no en cada letra. Si se sigue escribiendo, la respuesta anterior no cuenta.
- "Continuar" solo se activa si está libre. Mayúsculas y minúsculas son lo mismo.
- Sin conexión o si el servidor falla: "No se ha podido comprobar" y Reintentar.
- El servidor lo vuelve a mirar al guardar, como ya hace, por si alguien lo coge justo antes.
- Lo mismo al cambiarlo en Editar perfil, donde el tuyo de ahora cuenta como libre.

## Lo que no cambia

- La cuenta sigue naciendo privada; lo nuevo es que se pregunta al entrar.
- Velocidad, duración, horas y curvas nunca se enseñan. Sin rankings.
- La `v1.7`: sigue funcionando contra el servidor nuevo.
- La base de datos: ninguna tabla ni columna nueva. (Desde el 1/1/2027, dos en `usuarios`, `publicar_nuevas` y `ensenar_inclinacion_nuevas`: la visibilidad de las rutas nuevas va con la cuenta y no con el móvil.)
- La web. Al terminar, repasar que `/normas` y `/privacidad` sigan siendo ciertas.

## Qué se toca

**Servidor** (poco):
- una consulta nueva que dice si un @usuario está libre, para quien ha iniciado sesión aunque no esté en la comunidad;
- al entrar en la comunidad se puede mandar si la cuenta es pública; si no se manda, privada;
- el recorrido que ven los demás pierde los primeros y últimos 200 m;
- la lista de tus rutas dice cuáles están publicadas, con una sola consulta para todas;
- los km dejan de mandarse en el perfil.

**App:**

| Parte | Qué cambia |
|---|---|
| `MainActivity` y el menú | Orden, pestaña de arranque, punto rojo y a dónde se vuelve |
| `ComunidadFragment` | Pasa a ser Inicio |
| `PerfilFragment` y `cabecera_motero` | Cabecera nueva, común a los dos perfiles; el tuyo pasa a ser una lista con las publicadas |
| `GuardarRutaActivity`, `EditarRutaActivity` y `TelemetriaFragment` | Fila Visibilidad, su hoja y a dónde se va al terminar |
| `PublicarRutaActivity` y el ⋯ de `RutaDetalleActivity` | Se quitan la pantalla y las dos opciones del menú |
| `AjustesComunidadActivity` | Visibilidad de las rutas nuevas |
| `RutasPendientes`, `AlmacenRutas` y `SubidaPendientes` | Publicar después de subir. Las rutas que ya esperaban en el móvil no se publican |
| `OnboardingActivity` | El paso nuevo |
| `EntrarComunidadActivity` y `EditarPerfilActivity` | Comprobar el @usuario mientras se escribe y, al entrar, el interruptor de cuenta pública |
| `HistorialFragment` | Candado en las que solo ves tú |
| Textos | En la entrada, "Ninguna ruta se publica sola" y "Las eliges una a una" dejan de ser verdad: decir que se publican al guardarlas y que se puede elegir "Solo yo". También los de tu casa, por los 200 m; "dejarán de salir en Comunidad" pasa a "en Inicio", y los que digan cómo publicar |

También `distribucion.md` y `mapa.md` de la skill de diseño, en el mismo commit.

**Queda a criterio de quien lo programe:** las animaciones y las siluetas de carga.

## Fuentes

[Strava: quién ve tus actividades](https://support.strava.com/hc/en-us/articles/216919377-Activity-Privacy-Controls) ·
[Strava: lo que trae una cuenta nueva](https://support.strava.com/en-us/articles/15401763-your-privacy-defaults-when-you-create-a-strava-account) ·
[Strava: ocultar parte del mapa](https://support.strava.com/en-us/articles/15402012-edit-map-visibility) ·
[TikTok: quién ve cada vídeo](https://www.tiktok.com/support/faq_detail?id=7611812700171262475&category=web_account) ·
[Komoot: privacidad](https://www.komoot.com/help/privacy) ·
[REVER](https://apps.apple.com/us/app/rever-discover-map-navigate/id975571447) ·
[Instagram: cuentas privadas para jóvenes](https://about.instagram.com/blog/announcements/giving-young-people-a-safer-more-private-experience) ·
[TikTok: ajustes para menores de 18](https://support.tiktok.com/en/account-and-privacy/account-privacy-settings/privacy-and-safety-settings-for-users-under-age-18)

## Orden

1. **Fusionar el PR #19 como está previsto**, sin sacar versión de la app. Sirve para comprobar el servidor con Postgres y nadie nota nada.
2. **Este cambio, en una rama nueva**, en cuatro pasos que se pueden probar por separado:
   1. pestañas e Inicio;
   2. Perfil;
   3. visibilidad al guardar y al editar, los 200 m y el candado en Rutas;
   4. el paso de la bienvenida.
3. **Probarlo con dos o tres amigos y sacar la versión.**
4. **Después, con su propio diseño:** comentarios, campana y Descubrir.

Antes de programar cada pantalla, maqueta en claro y oscuro de Inicio, Perfil y Guardar ruta. Ahí se ve cómo destaca Grabar en la barra.

## Cómo se comprueba

- **Tests:** que la app se abre en Grabar solo con una ruta sin terminar, que una ruta en "Solo yo" no se publica nunca, que el recorrido público pierde los 200 m de cada punta, qué @usuarios salen libres, que una ruta pendiente se publica
  solo después de sus fotos y una sola vez, y que nadie ve publicadas las rutas de otro.
- **En el Xiaomi**, contra un servidor local en memoria: sin entrar en la comunidad, dentro sin seguir a nadie y con rutas; guardar con y sin
  internet, con las dos visibilidades; un @usuario libre, uno cogido y sin internet; abrir la app con una ruta en marcha y con una sin guardar; claro, oscuro y letra al 130 %.
- **La `v1.7`** contra el servidor nuevo: graba, guarda y lista.

## ¿Merece la pena?

- **TFG:** sí, pero con medida. Le da una idea clara al proyecto y casi todo reutiliza lo hecho. Los comentarios y la campana son opcionales.
- **App real:** sí. Es lo que la separa de una grabadora. Sin gente a la que seguir no basta: por eso Descubrir y los avisos van justo después.
