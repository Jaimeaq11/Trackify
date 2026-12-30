# Comunidad: plan de trabajo

> **Para quien lo ejecute:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development o superpowers:executing-plans, tarea a tarea.
> Las casillas (`- [x]`) sirven para llevar la cuenta.

**Objetivo:** que los usuarios puedan seguirse, publicar rutas sin enseñar su casa ni su velocidad, y verlas en un feed.

**Arquitectura:** una capa aparte en el servidor (`comunidad`) con sus tablas, su control de acceso y sus respuestas; las llamadas actuales de
rutas no cambian. La app añade una pestaña que solo habla con `/api/comunidad`.

**Tecnologías:** Java 21, Spring Boot 4, JPA, H2 en los tests; Kotlin, Material 3, Retrofit y MapLibre. Ninguna librería nueva.

**Diseño:** [2026-12-30-comunidad-design.md](../specs/2026-12-30-comunidad-design.md). Hay que leer los dos.

## Reglas para todas las tareas

- Rama `feature/comunidad`, creada desde `master` al día. **Sin commits intermedios:** uno al final con todo, con el formato de `CLAUDE.md`, y PR.
- Ninguna respuesta de `/api/comunidad` a otra persona lleva velocidad, duración, horas, inclinación por punto, correo, serie ni puntos ocultos.
- Las respuestas son `record` propios: nunca `Usuario`, `Ruta`, `Datos`, `Moto` ni `FotoRuta`.
- Sin acceso a algo → 404. Sin haber entrado, suspendido o con las normas sin aceptar → 403.
- Columnas nuevas en `usuarios`: opcionales o con valor por defecto, para que la versión desplegada siga funcionando.
- **No arrancar el servidor local contra Supabase durante el desarrollo:** crearía allí las tablas sin RLS. Se prueba con H2 en memoria.
- Textos en español, con los nombres del diseño. En la app, skill `diseno-trackify`; en la web, `diseno-web-trackify`.
- Pruebas solo en el Xiaomi, nunca en emulador.
- Tests del backend: `mvnw.cmd test` en `TrackifyBackend`. De la app: `gradlew.bat testDebugUnitTest` en `AndroidStudio`.

## Lo que más fácil sería que fallara

1. **Fotos de móviles modernos con otra foto dentro** (HDR, retrato): la segunda puede llevar su propia ubicación. No debe quedar nada → tarea 1.
2. **Quitar tu casa antigua y luego añadir otra:** al recalcular los mapas, la antigua no puede quedar destapada → tarea 3.
3. **Ruta larga en el mapa:** con 300 puntos en 200 km hay más de 0,5 km entre puntos, y la app lo tomaría por un salto del GPS y cortaría la línea → tarea 10.
4. **Doble toque en "Seguir" o "Me gusta" con mala conexión:** ni error ni duplicado → tarea 5.
5. **Eliminar la cuenta o la ruta con seguidores, "me gusta" y denuncias:** tiene que borrarse, no fallar por datos enlazados → tarea 7.

## Archivos

**Servidor** (`TrackifyBackend/src/main/java/com/jaime/trackifybackend/`):

| Archivo | Se encarga de |
|---|---|
| `services/LimpiaFotos.java` | Quitar los datos ocultos de una foto |
| `comunidad/RecorteRuta.java` | Quitar de un recorrido lo que cae en sitios ocultos |
| `comunidad/modelos/` | `Publicacion`, `SitioOculto`, `Seguimiento`, `MeGusta`, `Bloqueo`, `Denuncia` |
| `comunidad/repositorios/` | Uno por modelo |
| `comunidad/Acceso.java` | Decidir quién puede ver qué |
| `comunidad/MiembroService.java` | Entrar, salir, @usuario, normas y privacidad |
| `comunidad/SitiosOcultosService.java` | Sitios ocultos y recalcular mapas |
| `comunidad/SeguirService.java` | Seguir, solicitudes y bloqueos |
| `comunidad/PublicacionService.java` | Vista previa, publicar, feed y "me gusta" |
| `comunidad/DenunciaService.java` | Denuncias y moderación |
| `comunidad/Respuestas.java` | Todos los `record` que salen por la API |
| `comunidad/ComunidadController.java` | `/api/comunidad/**`, sin lógica |

**App:** se detallan en las tareas 10 a 13.

---

## Parte 1. Protección

### Tarea 1: Fotos sin ubicación

**Archivos:** crear `services/LimpiaFotos.java` y `LimpiaFotosTest.java`; modificar `ISubirArchivosService`, `impl/SubirArchivosService`.

**Produce:**
- `static byte[] LimpiaFotos.limpiar(byte[] foto)`; lanza `ErrorUsuario.datos("No se ha podido leer la foto")` si no es JPG, PNG o WEBP válido.
- `byte[] ISubirArchivosService.descargar(String url) throws IOException`; solo fotos nuestras.

**Cómo:** a nivel de bytes, sin volver a comprimir ni cargar la imagen en memoria.

| Formato | Se quita | Se conserva |
|---|---|---|
| JPG | APP1, APP13, COM, APP2 que no sea `ICC_PROFILE` y todo lo que haya tras el final de la imagen principal | Color (ICC) y un EXIF mínimo solo con el giro, si no es 1 |
| PNG | `eXIf`, `tEXt`, `zTXt`, `iTXt`, `tIME` y todo tras `IEND` | Lo demás |
| WEBP | `EXIF` y `XMP `; se corrigen las marcas de `VP8X` y el tamaño | Lo demás y un EXIF mínimo con el giro |

- [x] Tests, con una foto de prueba por formato con ubicación (se construye en el test): `jpgPierdeLaUbicacionYConservaElGiro`,
  `jpgPierdeLaSegundaFotoDeDentro`, `pngPierdeLosTextos`, `webpPierdeExifYXmpYCuadraSuTamano`, `limpiarDosVecesDaLoMismo`,
  `siNoEsUnaFotoLoDice`. En JPG y PNG, además, `ImageIO.read` la sigue leyendo con el mismo tamaño.
- [x] Ver que fallan, implementarlo y ver que pasan.
- [x] `SubirArchivosService.subir(byte[], …)` limpia siempre antes de subir: así valen también perfil y motos. Pasan `FotosRutaTest` y `MiniaturaTest`.

### Tarea 2: Recortar el recorrido

**Archivos:** crear `comunidad/RecorteRuta.java` y su test; modificar `services/Trazada.java`.

**Produce:**
- `record RecorteRuta.Zona(double latitud, double longitud, double distanciaKm)`: círculo con el centro ya desplazado.
- `static String RecorteRuta.de(List<Trazada.Punto> puntos, List<Zona> zonas)`: mismo formato que `trazada`, con inclinación 0. Vacía si quedan menos de
  2 km visibles.
- `Trazada.distanciaKm(lat1, lon1, lat2, lon2)` y `Trazada.de(puntos, maximoPuntos)`, públicos. `Trazada.de(puntos)` sigue dando 60.

**Cómo:** los puntos dentro de una zona pasan a ser "sin GPS" (0,0) y se llama a `Trazada.de(…, 300)`, que ya corta la línea ahí.

- [x] Tests: `sinSitiosSaleEntera`, `ocultaSalidaYLlegadaDeUnaRutaCircular`, `acabarEnUnBarSeVe`, `pasarPorCasaAMitadCortaLaLinea` (contiene `;;`),
  `conMenosDeDosKmVisiblesNoHayMapa`, `sinGpsNoHayMapa`, `nuncaLlevaInclinacion`, `ningunPuntoVisibleCaeEnUnaZona`.
- [x] Ver que fallan, implementarlo y ver que pasan, junto a `TrazadaTest` sin cambios.

---

## Parte 2. Servidor

**Hecha el 30/12/2026.** Lo que cambió al programarla:

- El desvío no es una fracción fija: **cada distancia sortea el suyo**, y se guarda también el de la mayor. Con uno fijo, los mapas publicados antes y
  después de reducir la distancia tendrían los centros en línea con la casa y se podría calcular. Para recalcular se usan las dos zonas.
- `BorradosComunidad` (sin depender de los demás servicios) lleva los borrados, y `Recorridos` las zonas y `recalcular`, para no crear dependencias circulares.
- Los tests de `Acceso` y de borrados están en `AccesoComunidadTest` y `DenunciaTest`, por la API.
- Solo salen fotos de perfil de nuestro almacén o de Google. Máximo de 20 sitios ocultos. Al salir, los bloqueos y la suspensión se quedan.
- **Por decidir en la tarea 8:** una publicación retirada por un admin se puede volver a publicar; para impedirlo hay que suspender a la persona.
- No se ha probado contra Postgres de verdad, solo con H2.

### Tarea 3: Miembros y sitios ocultos

**Archivos:** crear los seis modelos con sus repositorios, `MiembroService`, `SitiosOcultosService`, `Respuestas`, `ComunidadController` y
`ComunidadMiembroTest`, `SitiosOcultosTest`; modificar `models/Usuario.java`.

**Columnas nuevas de `Usuario`:** `nombreUsuario` (único, 20), `comunidadDesde` (`LocalDateTime`), `normasAceptadas` (`Integer`),
`comunidadSuspendida` y `cuentaPublica` (`boolean default false`).

**Tablas:** las del diseño, con pareja única en `seguimiento`, `me_gusta` y `bloqueo`. `sitio_oculto` guarda además `desvioNorte` y `desvioEste` (fracción de
la distancia, juntos como mucho 0,30, al azar una sola vez con `SecureRandom`), `distanciaMaximaM` (la mayor que ha tenido) y `borrado`.

**Produce:**
- `MiembroService.VERSION_NORMAS = 1`, `entrar(Usuario, String nombreUsuario, boolean mayorDe16, int normas)`, `salir(Usuario)`,
  `cambiarNombre(Usuario, String)`, `cambiarPrivacidad(Usuario, boolean publica)`, `aceptarNormas(Usuario, int)`, `estado(Usuario): Estado`.
- `SitiosOcultosService`: `listar`, `crear(Usuario, nombre, lat, lon, distanciaM)`, `editar(Usuario, id, …)`, `borrar(Usuario, id)`,
  `zonasParaPublicar(Usuario): List<Zona>`, `zonasParaRecalcular(Usuario): List<Zona>`.
- `record Estado(boolean dentro, String nombreUsuario, boolean publica, boolean suspendido, boolean normasPendientes, int solicitudes)`.
- `record Sitio(Long id, String nombre, double latitud, double longitud, int distanciaM)`: solo para su dueño y sin el desvío.

**Llamadas:** `GET /api/comunidad` (estado, siempre responde), `POST /entrar`, `DELETE /salir`, `PUT /nombre-usuario`, `PUT /privacidad`, `PUT /normas`,
`GET`/`POST /sitios-ocultos`, `PUT`/`DELETE /sitios-ocultos/{id}`.

**Reglas:**
- @usuario: `^[a-z0-9._]{3,20}$` tras pasar a minúsculas; prohibidos `admin`, `administrador`, `soporte`, `trackify`, `ayuda`, `comunidad`.
- Distancia entre 500 y 3.000 m; 1.500 si no se manda.
- Para publicar valen los sitios sin borrar con su distancia actual. **Para recalcular lo ya publicado, todos, también los borrados, con su distancia máxima.**
- Crear o ampliar recalcula las publicaciones; reducir, borrar o mover la distancia hacia abajo, no. Mover el punto borra el sitio y crea otro.
- Los borrados se eliminan del todo cuando el usuario no tiene ninguna publicación.
- Al pasar a pública, las solicitudes pendientes quedan aceptadas.

- [x] Tests de miembro: entrar bien; nombre repetido con otras mayúsculas, corto, con espacios o reservado (400); sin 16 años o sin normas (400); cualquier otra
  llamada sin entrar (403); normas antiguas (403 hasta aceptarlas).
- [x] Tests de sitios: 499 y 3.001 m (400); el sitio de otro (404); el desvío no sale en el JSON; el punto real queda siempre dentro, a un 70 % o más de la
  distancia (1.000 sitios al azar); `borrarCasaViejaYAnadirOtraNoDestapaLaVieja` (se termina en la tarea 6, cuando haya publicaciones).
- [x] Ver que fallan, implementarlo y ver que pasan.

### Tarea 4: Quién puede ver qué

**Archivos:** crear `comunidad/Acceso.java` y `AccesoTest.java`.

**Produce:**
- `Usuario miembro(Authentication)`: quien mira, o 403.
- `Usuario visible(Usuario mira, String nombreUsuario)`: 404 si no existe, no está en la comunidad, está suspendido o bloqueado por un admin, o hay bloqueo entre los dos.
- `boolean puedeVerPublicaciones(Usuario mira, Usuario autor)`: es él mismo, o es visible y tiene cuenta pública o seguimiento aceptado.
- `Publicacion publicacionVisible(Usuario mira, Long id)`: 404 si no puede.

- [x] Test con tabla: cuenta privada y pública × dueño, seguidor, solicitud pendiente, desconocido, bloqueado en cada sentido, suspendido (quien mira y el
  autor) y sin entrar.
- [x] Ver que falla, implementarlo y ver que pasa.

### Tarea 5: Seguir y bloquear

**Archivos:** crear `SeguirService.java` y `SeguirTest.java`; ampliar `ComunidadController` y `Respuestas`.

**Produce:**
- `enum Relacion { YO, NINGUNA, SOLICITADO, SIGUIENDO }`
- `record Motero(String nombreUsuario, String nombre, String fotoURL, Relacion relacion)`
- `record Perfil(String nombreUsuario, String nombre, String fotoURL, String pais, String biografia, long rutas, long km, long seguidores, long seguidos,
  boolean publica, Relacion relacion, boolean puedeVer)`
- `SeguirService`: `seguir`, `dejarDeSeguir`, `quitarSeguidor`, `solicitudes`, `aceptar`, `rechazar`, `bloquear`, `desbloquear`, `buscar`, `perfil`.

**Llamadas:** las de `/usuarios`, `/seguidores`, `/solicitudes` y `/bloqueados` del diseño.

**Reglas:** `km` y `rutas` cuentan solo lo publicado. Buscar: desde 2 letras, 20 resultados, sin bloqueados, y tratando `%` y `_` como texto. Listas de seguidores y
seguidos solo con acceso. Bloquear borra seguimientos y "me gusta" en los dos sentidos.

- [x] Tests: seguir a pública (`SIGUIENDO`) y a privada (`SOLICITADO` hasta aceptar); rechazar no deja rastro para quien pidió; `seguirDosVecesNoDuplica`; no
  se puede seguir a uno mismo (400); pasar a pública acepta las pendientes; pasar a privada conserva los seguidores; bloquear hace desaparecer a los dos entre sí;
  buscar `%` no devuelve a todos.
- [x] Ver que fallan, implementarlo y ver que pasan.

### Tarea 6: Publicar, feed y "me gusta"

**Archivos:** crear `PublicacionService.java` y `PublicacionTest.java`; ampliar `ComunidadController` y `Respuestas`; completar `SitiosOcultosTest`.

**Consume:** `RecorteRuta.de`, `zonasParaPublicar`, `zonasParaRecalcular`, `Acceso`, `LimpiaFotos`, `descargar`.

**Produce:**
- `record FotoPublica(String url, String miniatura)`
- `record PublicacionVista(Long id, Motero autor, String nombre, String descripcion, LocalDate fecha, long km, String moto, Double inclinacionIzquierda,
  Double inclinacionDerecha, String trazada, List<FotoPublica> fotos, long meGusta, boolean meGustaAMi)`
- `record VistaPrevia(PublicacionVista publicacion, boolean publicada, boolean tieneSitiosOcultos, boolean ocultaAlgo)`
- `vistaPrevia(Usuario, Long rutaId)`, `publicar(Usuario, Long rutaId, boolean ensenarInclinacion)`, `dejarDePublicar`, `feed(Usuario, Long antesDe)`,
  `deUsuario`, `meGusta`, `quitarMeGusta`, `quienesDieronMeGusta` (solo el autor), `recalcular(Usuario)`.

**Llamadas:** las de `/feed`, `/publicaciones` y `/rutas/{id}` del diseño, más `GET /rutas/{id}/publicacion` (`{"publicada": true}`, para el menú del detalle) y
`GET /publicaciones/{id}/me-gusta`.

**Reglas:**
- `moto` es marca y modelo, nunca el apodo. `km`, redondeados.
- Inclinación: `null` si no la enseña o si no se midió.
- Volver a publicar una ruta ya publicada solo cambia el interruptor: ni el mapa ni su sitio en el feed.
- Feed: 20 por página, de más nueva a más antigua por `id`. No sale la fecha de publicación.
- Antes de publicar se descargan y limpian las fotos de la ruta, fuera de la transacción. Si una cambia, se sube, se cambia su enlace y se borra la antigua. Si no
  se puede: 400 "La foto 2 no se puede preparar. Quítala y vuelve a probar." También se limpia la foto de perfil al entrar.
- Fotos y autor del feed se cargan en la misma consulta, no una por publicación.

- [x] Tests de publicar: nada publicado por defecto; la ruta de otro (404); fotos con ubicación limpias; interruptor encendido y apagado; editar la ruta cambia la publicación.
- [x] Tests de feed: 21 publicaciones en dos páginas sin repetir; solo de quien sigo y mías; dejar de seguir la quita; `meGustaDosVecesCuentaUno`; número de consultas
  igual con 1 que con 20 (como en `FotosRutaTest`).
- [x] **`nadaPrivadoSeEscapa`:** publica una ruta con valores reconocibles (velocidad 187,3; duración 4.321; hora 13:37; correo y serie únicos), pide como otra
  persona **todas** las llamadas de lectura y comprueba que ninguno aparece, que no hay claves `velocidad`, `duracion`, `hora`, `email` o `serie`, y que
  ningún punto cae en una zona.
- [x] Completar `borrarCasaViejaYAnadirOtraNoDestapaLaVieja`; añadir ampliar (recalcula) y reducir (no cambia lo publicado).
- [x] Ver que fallan, implementarlo y ver que pasan.

### Tarea 7: Denuncias y borrados

**Archivos:** crear `DenunciaService.java`, `DenunciaTest.java`, `BorradosComunidadTest.java`; modificar `CorreoService`, `DetallesUsuarioService.eliminar` y
`RutaService.borrar`.

**Produce:**
- `enum Motivo { CONDUCCION_PELIGROSA, CONTENIDO_OFENSIVO, ACOSO, DATOS_PERSONALES, SPAM, OTRO }`, `enum EstadoDenuncia { PENDIENTE, RETIRADA, SUSPENDIDA, DESESTIMADA }`
- `denunciar(Usuario, Long publicacionId, String nombreUsuario, Motivo, String comentario)`: publicación o cuenta, una de las dos; comentario de 500 como mucho.
- `pendientes()`, `retirar(Long)`, `suspender(Long)`, `desestimar(Long)`, `readmitir(Usuario)`.
- `CorreoService.enviarDenuncia(String para, String motivo, String enlace)`.
- `MiembroService.borrarTodo(Usuario)` y `PublicacionService.borrarDeRuta(Ruta)`, llamados desde los borrados actuales.

**Reglas:** la publicación denunciada desaparece para quien la denuncia. Repetir la denuncia no crea otra. Si falla el correo, la denuncia se guarda igual. La denuncia
guarda copia del nombre y la descripción, y sobrevive al borrado de cualquiera de los dos, sin el nombre de quien denunció.

- [x] Tests: lo anterior, y borrar ruta, cuenta y salir de la comunidad con seguidores, "me gusta", bloqueos, sitios y denuncias por medio. Tras salir, las rutas siguen.
- [x] Ver que fallan, implementarlo y ver que pasan **todos** los tests del backend.

---

## Parte 3. Web

### Tarea 8: Normas y privacidad

**Archivos:** crear `templates/normas.html`; modificar `PublicoController`, `Seguridad` (`/normas` pública), `privacidad.html`, pie de `landing.html` y `PublicoWebTest`.

- [x] Test: `/normas` se abre sin sesión y la privacidad ya no dice "tus rutas no son públicas".
- [x] Normas: qué no se puede publicar, no es una competición, cada uno responde de cómo conduce, 16 años, denunciar y qué pasa si se incumple.
- [x] Privacidad: qué ve cada uno; la casa y que solo la ves tú; **que un sitio borrado se guarda mientras haya rutas publicadas**; los enlaces de las fotos; quién
  modera; cómo salir. Jaime lee los dos textos antes de seguir.

### Tarea 9: Denuncias en el admin

**Archivos:** crear `controllers/web/AdminDenunciasController.java`, `templates/admin/denuncias.html` y su test; modificar las pestañas del admin, `admin/usuario.html`
(suspendido y "Readmitir") y `mapa-web.md`.

- [x] Tests: un usuario normal no entra (403); retirar, suspender y desestimar hacen lo suyo; el texto denunciado sale escapado, sin ejecutar HTML.
- [x] Implementarlo y verlo en el navegador en claro, oscuro y ancho de móvil.

---

## Parte 4. App

Archivos en `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/`. Cada pantalla: silueta al cargar, vacío, error con "Reintentar", claro, oscuro y
letra al 130 %.

### Tarea 10: Conexión y mapa de otros

**Archivos:** crear `ComunidadApi.kt` (interfaz y modelos con los mismos nombres que `Respuestas`), `TrazadaPublica.kt` y `TrazadaPublicaTest.kt`; modificar `ApiService.kt`
(`RetrofitClient.comunidad`), `MapaRuta.kt`, `TrazadaView.kt`.

**Produce:** `fun tramosPublicos(trazada: String): List<List<PuntoResponse>>`, `MapaRuta.pintarTramos(tramos)` y `TrazadaView.pintarLisa(trazada)`, las dos en un solo color.

- [x] Tests: solo `;;` corta la línea; **dos puntos a 2 km sin `;;` siguen unidos**; vacía da lista vacía.
- [x] Ver que fallan, implementarlo y ver que pasan.

### Tarea 11: Entrar, sitios ocultos y ajustes

**Archivos:** crear `EntrarComunidadActivity.kt`, `SitiosOcultosActivity.kt`, `SitioOcultoActivity.kt` (mapa, círculo y distancia), `AjustesComunidadActivity.kt`,
`CasaProbable.kt` y su test; modificar `AjustesActivity`, `AcercaDeActivity` y `EditarPerfilActivity`.

**Produce:** `fun casaProbable(rutas: List<RutaResponse>): Pair<Double, Double>?`: la salida más repetida, agrupando a menos de 300 m; `null` con menos de 2 iguales. Se calcula
en el móvil.

- [x] Tests de `casaProbable`: ninguna ruta, todas distintas, dos casas (gana la más repetida) y rutas sin GPS.
- [x] Entrar: qué es → @usuario → 16 años y normas → tu casa. Sin marcarla: "Se verá dónde empiezan y acaban tus rutas".
- [x] Ajustes › Comunidad: cuenta pública (avisando), sitios ocultos, bloqueados y salir (con confirmación en rojo).
- [x] Probar en el Xiaomi contra el servidor en memoria.

### Tarea 12: Publicar

**Archivos:** crear `PublicarRutaActivity.kt`; modificar `menu_ruta_detalle.xml`, `RutaDetalleActivity.kt`, `TelemetriaFragment.kt` (aviso tras guardar) y `Ajustes.kt`
(`ensenarInclinacion`, `true` por defecto).

- [x] ⋯ con "Publicar ruta" o "Dejar de publicar". Sin haber entrado, "Publicar ruta" lleva a entrar y vuelve.
- [x] Vista previa con `VistaPrevia`; si no hay sitios ocultos, lo avisa con "Añadir". Sin rutas pendientes de subir: se publica solo lo que ya está en el servidor.
- [x] El aviso tras guardar ofrece "Publicar" si estás en la comunidad y la ruta ha subido; si no, sigue como ahora.
- [x] Probar en el Xiaomi: ruta normal, sin GPS, corta, con fotos y sin conexión.

### Tarea 13: Feed, buscador y perfiles

**Archivos:** crear `ComunidadFragment.kt`, `PublicacionAdapter.kt`, `PublicacionActivity.kt`, `PerfilMoteroActivity.kt`, `ListaMoterosActivity.kt` (buscador, solicitudes, seguidores,
seguidos, bloqueados y "me gusta"), `HojaDenuncia.kt`; modificar `bottom_nav_menu.xml`, `MainActivity.kt`, `PerfilFragment.kt`.

- [x] Quinta pestaña entre Rutas y Datos. La app sigue abriéndose en Grabar y la pestañita de la ruta en marcha sigue funcionando.
- [x] El feed usa el minimapa de Rutas en grande, no un mapa por tarjeta. Carga la página siguiente al llegar abajo y se recarga deslizando.
- [x] "Me gusta" y "Seguir" cambian al tocar y vuelven atrás si falla.
- [x] Punto en la pestaña con solicitudes pendientes. Perfil: rutas publicadas, km, seguidores y seguidos.
- [x] Una publicación que ya no se puede ver dice "Esta ruta ya no está disponible".
- [x] Probar en el Xiaomi con tres cuentas: privada, pública y bloqueada. Comprobar que grabar, guardar y Rutas siguen igual.

---

## Cierre

### Tarea 14: Comprobar y publicar

- [x] Pasan todos los tests del backend y de la app. La `v1.7` graba, guarda y lista contra el servidor nuevo.
- [x] Actualizar `mapa.md`, `distribucion.md`, `mapa-web.md`, el traspaso y `docs/defensa/notas-memoria.md`.
- [x] Apuntar en `docs/defensa/estudio-defensa.md` qué hay que entender: relaciones con pareja única, control de acceso en un solo sitio, por qué 404 y no 403, por qué se
  desplaza el círculo y qué son los datos ocultos de una foto.
- [x] Revisión de código de la rama, commit único y PR. Fusionar solo con los tests en verde y el OK de Jaime.
- [ ] Nada más desplegar, activar el RLS en `publicacion`, `sitio_oculto`, `seguimiento`, `me_gusta`, `bloqueo` y `denuncia`, y comprobarlo en Supabase.
- [ ] Prueba con dos o tres amigos antes de publicar la versión. Antes de abrirlo a cualquiera: edad mínima legal, lectura de las normas y formularios de Play.
