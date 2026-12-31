# Trackify como red social: plan de trabajo (Implementation Plan)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** que la app se abra en las rutas de la gente que sigues, que las tuyas se publiquen al guardarlas si no dices lo contrario, y que lo propio siga a un toque.

**Architecture:** se reordena lo que ya existe. `ComunidadFragment` pasa a ser Inicio y `PerfilFragment` pasa a ser una lista; publicar deja de tener pantalla propia y se convierte en
un dato más al guardar, que también viaja en la cola de rutas sin conexión. El servidor solo cambia en cinco puntos, sin tablas ni columnas nuevas.

**Tech Stack:** Kotlin, vistas XML con Material 1.10.0, Retrofit, WorkManager y JUnit en la app; Java 21, Spring Boot 4, JPA y H2 en los tests del servidor. Ninguna librería nueva.

**Spec:** [2026-12-31-red-social-design.md](../specs/2026-12-31-red-social-design.md). Hay que leer los dos.

## Global Constraints

- **Antes de empezar:** PR #19 fusionado, RLS activado en sus seis tablas y servidor comprobado con Postgres. Rama `feature/red-social` desde `master` al día.
- **Lo hace un subagente por tarea y otro la revisa** (elegido por Jaime). De una en una: comparten archivos. Al revisor se le pasa la diferencia con la tarea anterior, sin commit.
- **Sin commits por tarea:** uno al final con todo, cuando Jaime lo pida, con el formato `commit <N>:` y sin `Co-Authored-By`.
- Ninguna tabla ni columna nueva. La `v1.7` tiene que seguir grabando, guardando y listando contra el servidor nuevo.
- A otra persona nunca le llega velocidad, duración, horas ni en qué curva fue la inclinación. Sin rankings.
- La cuenta nace privada. Una ruta guardada antes de entrar o antes de este cambio **nunca** se publica sola.
- Se quitan **200 m** de cada punta. Los sitios ocultos siguen aparte (1,5 km por defecto).
- El @usuario se comprueba **0,4 s** después de dejar de escribir.
- Pestañas: **Inicio, Rutas, Grabar, Datos, Perfil**. "Entrar en la comunidad" y Ajustes › Comunidad se siguen llamando así.
- Textos en español, los del diseño al pie de la letra. En la app, skill `diseno-trackify`; en la web, `diseno-web-trackify`.
- No arrancar el servidor contra Supabase mientras se desarrolla: se usa `trackify-memoria`. Pruebas en el Xiaomi, nunca en emulador.
- Tests del servidor: `cd TrackifyBackend; .\mvnw.cmd test "-Dtest=Clase"`. De la app: `cd AndroidStudio; .\gradlew.bat testDebugUnitTest --tests "*Clase"`.

Abreviaturas: `app/` es `AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/`, `app-test/` lo mismo en `src/test`, `res/` es `AndroidStudio/app/src/main/res/`,
`srv/` es `TrackifyBackend/src/main/java/com/jaime/trackifybackend/` y `srv-test/` lo mismo en `src/test`.

## Review Focus

1. **Elegir "Solo yo" y girar el móvil, pulsar "Seguir grabando" o que se cierre la app:** al volver sigue en "Solo yo". Si no, se publicaría sin querer → tarea 7.
2. **Estar parado en la puerta con el GPS bailando, o que el primer punto salga a kilómetros:** los 200 m tienen que tapar igual la puerta → tarea 4.
3. **La ruta se publica pero se pierde la respuesta:** al reintentar no se duplica ni sale un aviso de error → tarea 6.
4. **Escribir el @usuario con `@`, mayúsculas o un espacio detrás** (lo pone el teclado): vale igual → tarea 9.
5. **Hacer pública la cuenta y guardar una ruta justo después:** la fila tiene que decir "Todos", no "Seguidores" → tarea 7.

## Archivos

| Archivo | Se encarga de |
|---|---|
| `app/InicioFragment.kt` (antes `ComunidadFragment.kt`) | El feed y sus estados |
| `app/CabeceraPerfil.kt` (nuevo) | Rellenar foto, cifras, nombre y descripción, en los dos perfiles |
| `app/Visibilidad.kt` (nuevo) | Quién ve una ruta: el dato y sus textos |
| `app/HojaVisibilidad.kt` (nuevo) | La hoja para elegirlo, en Guardar, Editar y Ajustes |
| `app/ComprobadorNombre.kt` (nuevo) | Esperar, preguntar y descartar respuestas viejas del @usuario |
| `srv/comunidad/RecorteRuta.java` | Además de los sitios ocultos, los 200 m |

Se borran `PublicarRutaActivity.kt`, `activity_publicar_ruta.xml` y `esqueleto_publicar.xml`.

---

## Parte 0. Ver antes de programar

### Task 1: Maquetas

**Files:** ninguno del repo. Maquetas: <https://claude.ai/artifact/B1cZ3zXV9mLTDhHNbwG9wh>.

- [x] Leer `mapa.md`, `distribucion.md` y `aspecto.md`. Dibujar, en claro y oscuro: Inicio (con rutas, vacío y fuera de la comunidad), Perfil propio y ajeno, Guardar ruta con la hoja de
  Visibilidad abierta, y el paso del @usuario. En la barra, dos formas de destacar Grabar.
- [ ] Enseñárselas a Jaime y esperar su visto bueno. **No se toca ningún XML hasta tenerlo.** Lo que cambie se corrige en el diseño y aquí.

---

## Parte 1. Pestañas e Inicio

### Task 2: Pestañas e Inicio

**Files:** Rename `app/ComunidadFragment.kt` → `app/InicioFragment.kt`, `res/layout/fragment_comunidad.xml` → `fragment_inicio.xml` · Create `res/drawable/ic_inicio.xml` ·
Modify `res/menu/bottom_nav_menu.xml`, `app/MainActivity.kt`, `app/MiniRuta.kt` · Test `app-test/MiniRutaTest.kt`

**Interfaces — Produces:** `fun abrirEnGrabar(grabando: Boolean, pendiente: Boolean, subiendo: Boolean): Boolean`, en `MiniRuta.kt`, y `MainActivity.irARutas()`.

- [ ] **Test:** `seAbreEnGrabarSoloConUnaRutaSinTerminar`: `abrirEnGrabar(false, false, false)` es falso y con cualquiera de los tres a `true` es verdadero. Ver que falla, implementarlo y ver que pasa.
- [ ] **Barra:** `nav_inicio`, `nav_rutas`, `nav_telemetria`, `nav_estadisticas`, `nav_perfil`, con el mismo orden en `cambiarFragment`. Grabar, como en la maqueta. `ultimaPestana` empieza en
  `nav_inicio` y el punto de solicitudes pasa a esa pestaña.
- [ ] **Arranque** sin `savedInstanceState`: Inicio, o Grabar si `abrirEnGrabar(...)`. La pestaña inicial se marca **antes** de poner el listener, para que no se anime.
- [ ] **Inicio** es el feed de ahora, con "Trackify" como título y buscar y solicitudes arriba. Sin cifras propias: van en Rutas, Datos y Perfil.
- [ ] **Fuera de la comunidad**, al entrar en la pestaña pide tus rutas, como hace `HistorialFragment`. Si falla o no hay ninguna, sale solo la invitación.
- [ ] **Estados**, los del diseño:

| Situación | Qué sale |
|---|---|
| Dentro, sin rutas que enseñar | "Aquí verás las rutas de otros", "Buscar moteros" (azul) e "Invitar a un amigo" (gris), los dos a lo ancho y de 60dp |
| Fuera | Título "Descubre rutas de otros moteros"; texto "Sigue a otros moteros, mira por dónde van y comparte tus rutas. Es opcional: puedes grabar sin entrar."; botón "Entrar en la comunidad" (decidido por Jaime: no "Crear mi perfil") y las tres últimas con `RutaAdapter` y "Ver todas" → `irARutas()`. Sin iconos arriba |
| Normas nuevas o suspendido | Los avisos de `mostrarFuera` que ya hay |
| Sin conexión | "No se pudo cargar" y "Reintentar"; si ya había rutas, se quedan y solo se avisa |

- [ ] **En el Xiaomi:** los cuatro estados; abrir con ruta en marcha y con una sin guardar; minimizar (vuelve a la última pestaña, o a Inicio); girar en cada pestaña; Inicio no enciende el GPS del mapa de Grabar
  ni pide permisos; cerrar sesión y entrar con otra cuenta no enseña las rutas de la anterior.

---

## Parte 2. Perfil

### Task 3: Cabecera como la de Instagram

**Files:** Create `app/CabeceraPerfil.kt`, `res/layout/cabecera_perfil.xml`, `res/drawable/ic_candado.xml` · Modify `srv/comunidad/Respuestas.java`, `srv/comunidad/SeguirService.java`,
`srv/comunidad/repositorios/PublicacionRepository.java`, `app/ComunidadApi.kt`, `app/PerfilFragment.kt`, `app/PerfilMoteroActivity.kt`, `res/layout/fragment_perfil.xml`, `cabecera_motero.xml`,
`fila_comunidad.xml` · Test `srv-test/controllers/PublicacionTest.java`

**Interfaces — Produces:** `Perfil` sin `km`, en el servidor y en la app;
`fun View.pintarCabecera(perfil: Perfil, alTocarRutas: (() -> Unit)?)`, que sustituye a `pintarComunidad`.

- [ ] **Test del servidor:** en `nadaSePublicaSolo`, las dos comprobaciones de `$.km` del perfil pasan a `jsonPath("$.km").doesNotExist()`. Ver que falla; quitar `km` de `Perfil` y la consulta `km` del
  repositorio, y ver que pasa. Los km de cada publicación se quedan.
- [ ] **Cabecera común:** foto con Rutas, Seguidores y Seguidos al lado; debajo, nombre · país y descripción.
- [ ] **Perfil propio:** una lista con `ListaPublicaciones`, que con cabecera ya quita el autor de cada tarjeta. Cabecera: `@usuario` con candado si `!perfil.publica`, ✎ y ⚙ arriba; la cabecera común; Mis motos con "Añadir"; y el título "Publicadas".
  Tocar "Rutas" baja hasta ese título. Sin ninguna: "Las rutas que guardes saldrán aquí, menos las que marques como «Solo yo»."
- [ ] **Fuera de la comunidad:** título "Perfil", foto, nombre, país, descripción y motos. Sin cifras ni "Publicadas", y sin pedir publicaciones.
- [ ] Las publicadas se piden al entrar en la pestaña; al volver de otra pantalla solo `lista.repasar()`, para no perder por dónde ibas.
- [ ] **Perfil de otro:** `@usuario` como título, la misma cabecera y Seguir. Sin motos. El texto de quien no ha publicado, en el propio, es el de arriba.
- [ ] `PublicacionTest` y `SeguirTest` en verde. **En el Xiaomi:** propio (dentro, fuera, sin motos, sin publicadas, con más de 20), ajeno (público, privado y solicitado), cifras de cuatro números y letra al 130 %.

---

## Parte 3. Quién ve cada ruta

### Task 4: Quitar los 200 m de cada punta

**Files:** Modify `srv/comunidad/RecorteRuta.java` · Test `srv-test/comunidad/RecorteRutaTest.java`, `srv-test/controllers/SitiosOcultosTest.java`

**Interfaces — Produces:** `static final double OCULTO_EN_LAS_PUNTAS_KM = 0.2` y `static List<Punto> sinPuntas(List<Punto> puntos)`. `RecorteRuta.de(puntos, zonas)` la aplica siempre, antes de las zonas, así que
vale también al recalcular.

**Cómo:** se oculta desde el principio hasta el primer punto a más de 200 m **en línea recta** de la salida, y lo mismo desde el final. Se mide en línea recta y no por metros recorridos porque, parado en la puerta,
el GPS baila y suma metros que no existen: los 200 se gastarían sin salir de casa. Si entre dos puntos hay salto (`Trazada.haySalto`), la cuenta empieza otra vez en el segundo.

**Ampliado al programarlo:** en las puntas cuenta como salto más de 200 m entre puntos seguidos, y se oculta en toda la ruta lo que pase a menos de 200 m de la salida o la llegada.

- [ ] **Tests nuevos** (`tramo` pone un punto cada 111 m, así que los dos primeros caen dentro):

```java
@Test
void quitaLos200MetrosDeCadaPunta() {
    assertThat(RecorteRuta.de(tramo(0, 100), List.of())).startsWith("37.00200,").endsWith("37.09800,-6.50000,0");
}

@Test
void paradoEnLaPuertaConElGpsBailandoTambienLaTapa() {
    List<Punto> ruta = new ArrayList<>();
    for (int i = 0; i < 60; i++) ruta.add(new Punto(CASA + (i % 2) * 0.0003, LON, 0)); // 2 km de baile en 33 m
    ruta.addAll(tramo(1, 100));
    assertThat(RecorteRuta.de(ruta, List.of())).startsWith("37.00200,");
}

@Test
void unPrimerPuntoLejosNoDestapaLaSalida() {
    List<Punto> ruta = new ArrayList<>(List.of(new Punto(37.5, LON, 0)));
    ruta.addAll(tramo(0, 100));
    assertThat(RecorteRuta.de(ruta, List.of())).startsWith("37.00200,");
}

@Test
void unaRutaQueNoSeAlejaNoTieneMapa() {
    assertThat(RecorteRuta.de(tramo(0, 1), List.of())).isEmpty();
}
```

- [ ] Ver que fallan e implementarlo.
- [ ] Ajustar los que contaban con ver las puntas: `sinSitiosSaleEntera` pasa a `quitaLos200MetrosDeCadaPunta`; `acabarEnUnBarSeVe` termina en `37.09800`. En `SitiosOcultosTest.anadirUnSitioRecalculaLoPublicado`, la primera latitud
  es `CASA + 0.002` y la última `CASA + 0.098`. En `conMenosDeDosKmVisiblesNoHayMapa`, 34 puntos quedarían justo en 2 km: pasar a 36 y corregir los km de los comentarios
  (también en `lasDosPartesVisiblesSumanParaLosDosKm`).
- [ ] `"-Dtest=RecorteRutaTest,SitiosOcultosTest,PublicacionTest,AccesoComunidadTest"` en verde. Si falla otra comprobación, mirar antes si es por las puntas y no cambiarla a ciegas.

### Task 5: Saber qué rutas están publicadas, y el candado

**Files:** Modify `srv/models/Ruta.java`, `srv/controllers/RutaController.java`, `srv/comunidad/repositorios/PublicacionRepository.java`, `srv/comunidad/Respuestas.java`, `srv/comunidad/PublicacionService.java`,
`app/ApiService.kt`, `app/ComunidadApi.kt`, `app/RutaAdapter.kt`, `app/HistorialFragment.kt`, `res/layout/item_ruta.xml` · Test `srv-test/controllers/PublicacionTest.java`, `app-test/ComunidadTest.kt`

**Interfaces — Produces:**
- `Ruta.publicada` (`Boolean`, `@Transient` de JPA: no crea columna). La rellenan `GET /api/rutas` y `PUT /api/rutas/{id}`
- `Set<Long> PublicacionRepository.rutasPublicadas(Long autorId)`
- `Respuestas.Publicada(boolean publicada, Boolean ensenarInclinacion)`; el segundo, nulo si no está publicada
- `RutaResponse.publicada: Boolean? = null` y `fun RutaResponse.soloLaVesTu(enComunidad: Boolean): Boolean`
- `RutaAdapter(rutas, conMoto, conCandado: Boolean, onRutaClick)`

- [ ] **Tests del servidor:** `laListaDiceCualesEstanPublicadas` (dos rutas, una publicada: `true` y `false`; las de otro no influyen; editar la publicada devuelve `publicada: true`) y
  `laListaHaceLasMismasConsultasConUnaQueConVeinte`, contando consultas como `elFeedHaceLasMismasConsultasConUnaQueConVeinte`.
- [ ] **Test de la app:** `soloLaVesTu(true)` es verdadero con `publicada = false` y falso con `true` o `null`; `soloLaVesTu(false)`, siempre falso. El `null` es un servidor antiguo: sin él saldría el candado en todas.
- [ ] Ver que fallan, implementarlo y ver que pasan.
- [ ] Candado junto a la fecha con `contentDescription = "Solo la ves tú"`. La lista se repinta también si cambia `enComunidad()`, no solo si cambian las rutas. **En el Xiaomi:** dentro y fuera de la comunidad.

### Task 6: Publicar también lo que se guardó sin conexión

**Files:** Create `app/Visibilidad.kt` · Modify `app/AlmacenRutas.kt`, `app/SubidaPendientes.kt`, `app/RutasPendientes.kt`, `app/HojaPendientes.kt`, `app/HistorialFragment.kt` · Test `app-test/AlmacenRutasTest.kt`

**Interfaces — Produces:**
- `data class Visibilidad(val publicar: Boolean, val ensenarInclinacion: Boolean) : Serializable`
- `RutaPendiente` suma `publicar`, `ensenarInclinacion` y `noPublicada`, los tres `Boolean = false`
- `AlmacenRutas.guardar(ruta, email, idServidor, fotosSubidas, visibilidad: Visibilidad? = null)` y `RutasPendientes.guardar(context, ruta, fotos, idServidor, fotosSubidas, visibilidad: Visibilidad? = null, alTerminar)`
- `ServidorRutas.publicar(id: Long, ensenarInclinacion: Boolean): Respuesta`

La elección va en la ficha y no en `NuevaRutaRequest`: no es un dato de la ruta. Una ficha antigua no trae los campos y Gson los deja en `false`, que es "no publicar".

- [ ] **Tests** (el servidor de mentira apunta el orden en `pasos`: `"ruta"`, `"foto"`, `"publicar"`):

| Test | Comprueba |
|---|---|
| `sePublicaUnaVezYDespuesDeSusFotos` | Con dos fotos, `pasos == [ruta, foto, foto, publicar]` y la ficha se borra |
| `enSoloYoNoSePublicaNunca` | Sin `visibilidad`, o con `publicar = false`, no hay `"publicar"` |
| `unaFichaDeAntesNoSePublica` | JSON escrito a mano sin los campos nuevos: se sube y no se publica |
| `siSePierdeLaRespuestaAlPublicarSoloSeRepiteEso` | `Reintentar` al publicar: `subir` da `true`; al repetir, `pasos` suma solo `publicar`, y no queda ficha ni aviso |
| `siElServidorNoDejaPublicarSeAvisaYNoSeReintenta` | `Rechazada`: `subir` da `false`, la ficha queda con `noPublicada`, y otra vuelta no llama al servidor |
| `siSeBorraMientrasSeSubeNoSePublica` | Se borra la ficha durante la subida: no hay `"publicar"` (se vuelve a leer la ficha justo antes) |
| `elAvisoDeRutas` (ampliado) | Los textos de abajo |

- [ ] Ver que fallan e implementarlo: `noPublicada` se salta en `subir` y en `subirSiHay`; publicar bien pone `Comunidad.feedViejo = true`.
- [ ] **Textos de `textoPendientes`:**

| Qué queda | Título | Texto |
|---|---|---|
| Una por subir, y se publicará | 1 ruta sin subir | Se subirá y se publicará sola con internet |
| Varias, y todas se publicarán | 3 rutas sin subir | Se subirán y se publicarán solas con internet |
| Varias mezcladas, o ninguna se publica | Como ahora | Como ahora |
| Ya subidas y falta publicarlas, con fotos pendientes o no | 1 ruta sin publicar / 2 rutas sin publicar | Se publicará sola con internet / Se publicarán solas con internet |
| Ya subidas, no se publican y faltan fotos | Como ahora | Como ahora |
| Solo las que no se pudieron publicar | 1 ruta no se ha publicado / 2 rutas no se han publicado | Toca para verlo |

  Si hay de varios tipos, manda la primera fila que se cumpla; las que no se pudieron subir, como ahora, solo si no queda nada en marcha.

- [ ] En la hoja, una `noPublicada` dice "Está guardada, pero solo la ves tú. Puedes publicarla en Editar ruta", y su papelera quita solo el aviso, sin preguntar.
  En una ya subida que espera a publicarse, "Ruta ya subida. Falta: 2 fotos y publicarla"; su papelera pregunta "¿No publicar esta ruta?", con "La ruta se queda, pero sin publicar y sin las fotos que falten".
- [ ] `HistorialFragment` recarga si cambia el estado de alguna pendiente, no solo si hay menos: la que no se pudo publicar ya está subida y tiene que salir en la lista.
- [ ] `--tests "*AlmacenRutasTest"` en verde.

### Task 7: Elegir quién la ve, al guardar y al editar

**Files:** Create `app/HojaVisibilidad.kt`, `res/layout/hoja_visibilidad.xml` · Modify `app/Visibilidad.kt`, `app/Ajustes.kt`, `app/SessionManager.kt`, `app/Comunidad.kt`, `app/GrabacionRuta.kt`, `app/GuardarRutaActivity.kt`,
`app/EditarRutaActivity.kt`, `app/AjustesComunidadActivity.kt`, `app/TelemetriaFragment.kt`, `app/MainActivity.kt`, `app/RutaDetalleActivity.kt`, `app/ComunidadApi.kt`, `res/menu/menu_ruta_detalle.xml`,
`AndroidManifest.xml`, los layouts de esas pantallas, y en el servidor `ComunidadController`, `PublicacionService`, `RecorteRuta` y `Respuestas` · Delete `PublicarRutaActivity.kt` y sus dos layouts ·
Test `app-test/VisibilidadTest.kt`, `srv-test/controllers/PublicacionTest.java`

**Interfaces**
- Consumes: `Visibilidad` y las firmas de la tarea 6; `Publicada` de la 5; `irARutas` de la 2.
- Produces:
  - `fun Visibilidad.texto(cuentaPublica: Boolean): String` → "Todos", "Seguidores" o "Solo yo"
  - `fun visibilidadInicial(enComunidad: Boolean, elegida: Visibilidad?, porDefecto: Visibilidad): Visibilidad`
  - `Ajustes.visibilidadNuevas(context): Visibilidad` (`true, true` si nunca la ha cambiado) y `Ajustes.guardarVisibilidadNuevas(context, v)`; sustituyen a `ensenarInclinacion`
  - `SessionManager.guardarEnComunidad(dentro, nombreUsuario, publica: Boolean = false)` y `cuentaPublica(): Boolean`
  - `GrabacionRuta.visibilidad: Visibilidad?`, guardada en disco con la ruta y borrada en `iniciar` y `terminar`
  - `class HojaVisibilidad(context, inicial: Visibilidad, cuentaPublica: Boolean, conEnlaceAAjustes: Boolean, alElegir: (Visibilidad) -> Unit)` con `abrir()`
  - `MainActivity.alGuardarRuta(mensaje: String, ruta: RutaResponse?, publicada: Boolean)`

- [ ] **Tests:** `elTextoDependeDeLaCuenta` (los tres textos); `fueraDeLaComunidadNuncaSePublica` (`visibilidadInicial(false, null, Visibilidad(true, true)).publicar` es falso);
  `loElegidoGanaALoQueSalePorDefecto` (`visibilidadInicial(true, Visibilidad(false, true), Visibilidad(true, true)).publicar` es falso). Ver que fallan, implementarlo y ver que pasan.
- [ ] **Hoja:** la primera opción es "Todos · La verá cualquiera de la comunidad" o "Seguidores · La verán quienes te siguen"; la segunda, "Solo yo · No la verá nadie más". "Enseñar la inclinación" desaparece con "Solo yo".
  Abajo, "Cambiar lo que sale por defecto ›", que abre Ajustes › Comunidad.
- [ ] **Ajustes › Comunidad:** fila "Visibilidad de las rutas nuevas", con la misma hoja y sin ese enlace. No toca las guardadas. Lo elegido en una ruta no cambia lo que sale por defecto. `cambiar(publica)` guarda el `Estado` que
  devuelve el servidor, para que la fila diga "Todos" al momento.
- [ ] **Guardar ruta:** fila "Visibilidad" bajo las fotos, solo con `enComunidad()`. Lo elegido se apunta al momento en `GrabacionRuta.visibilidad`, y de ahí se lee al volver. Con fotos y sin "Solo yo", bajo ellas:
  "Revisa que no se vea tu casa ni la matrícula" (el aviso que tenía la pantalla que se quita).
- [ ] **Al guardar:** ruta → fotos → `publicar`, con "Publicando ruta" y "Subir más tarde" a los 10 s. Según acabe:

| Resultado | Mensaje | A dónde va |
|---|---|---|
| Publicada | Ruta publicada | Inicio |
| Solo yo, o fuera de la comunidad | Ruta guardada | Rutas |
| Falla la red al publicar | Ruta guardada. Se publicará sola con internet. | Rutas |
| El servidor no deja | Ruta guardada, pero no publicada: solo la ves tú. | Rutas |
| Sin conexión, y se iba a publicar | Ruta guardada en el móvil. Se subirá y se publicará sola con internet. | Rutas |
| Descartada | Ruta descartada | Se queda en Grabar |

  `GuardarRutaActivity` lo devuelve con `EXTRA_MENSAJE`, `EXTRA_RUTA` y el nuevo `EXTRA_PUBLICADA`, y `TelemetriaFragment` se lo pasa a `alGuardarRuta`. El mensaje lleva "Ver ruta" si ya está subida. Si se publica, `Comunidad.feedViejo = true`.
- [ ] **Editar ruta:** la misma fila, solo en la comunidad y con `GET /rutas/{id}/publicacion` ya respondido; sin conexión no sale, como la moto. Al guardar, si pasa a "Solo yo": "¿Dejar de publicar esta ruta?", con el texto de ahora sobre
  los «me gusta». Primero se guarda la ruta y luego la visibilidad; si falla lo segundo, se queda en la pantalla y lo dice. Devuelve la ruta con `publicada` al día.
- [ ] **Quitar:** `PublicarRutaActivity`, las dos opciones del ⋯, `publicada` en el detalle y `publicarRutaLauncher`. En el servidor, `vista-previa`, `VistaPrevia`, `vistaPrevia`, `ocultaAlgo` y sus comprobaciones en `PublicacionTest`. `./gradlew assembleDebug` y los tests del servidor, en verde.
- [ ] **En el Xiaomi:** con y sin internet, con las dos visibilidades, con y sin fotos, sin GPS y con el modo avión a mitad. Elegir "Solo yo" y girar, "Seguir grabando" y volver a finalizar, y matar la app: sigue en "Solo yo". Poner la cuenta
  pública y guardar después: dice "Todos". Editar una antigua, publicarla y volver a "Solo yo". Salir de la comunidad con una ruta esperando.

---

## Parte 4. Entrar y bienvenida

### Task 8: El servidor dice si un @usuario está libre

**Files:** Modify `srv/comunidad/ComunidadController.java`, `srv/comunidad/MiembroService.java`, `srv/comunidad/Respuestas.java` · Test `srv-test/controllers/ComunidadMiembroTest.java`

**Interfaces — Produces:**
- `GET /api/comunidad/nombre-libre?nombre=x` → `Respuestas.NombreLibre(boolean libre)`, para quien ha iniciado sesión aunque no esté dentro (`acceso.usuario`)
- `NombreLibre MiembroService.nombreLibre(Usuario u, String escrito)`; el método privado que valida pasa a llamarse `validarNombre`
- `Entrada(String nombreUsuario, Boolean mayorDe16, Integer normas, Boolean publica)` y `entrar(Usuario u, String nombreUsuario, boolean mayorDe16, Integer normas, boolean publica)`; sin mandarla, privada

- [ ] **Tests:** `unNombreLibreSePuedePreguntarSinEstarDentro` (libre: `true`; cogido, también en mayúsculas, reservado como `admin` o mal escrito como `ab`: `false`), `elMioCuentaComoLibre`, `sinSesionNoSePuedePreguntar` (401),
  `seEntraConLaCuentaPublicaSiSePide` y `sinDecirNadaNacePrivada`.
- [ ] Ver que fallan, implementarlo y ver que pasan: `"-Dtest=ComunidadMiembroTest"`.

### Task 9: Comprobarlo mientras se escribe, y cuenta pública al entrar

**Files:** Create `app/ComprobadorNombre.kt` · Modify `app/ComunidadApi.kt`, `app/Comunidad.kt`, `app/EntrarComunidadActivity.kt`, `app/EditarPerfilActivity.kt`, `res/layout/activity_entrar_comunidad.xml`, `activity_editar_perfil.xml` ·
Test `app-test/ComprobadorNombreTest.kt`, `app-test/ComunidadTest.kt`

**Interfaces**
- Consumes: lo de la tarea 8.
- Produces:

```kotlin
sealed interface EstadoNombre {
    data object Vacio : EstadoNombre
    data class MalEscrito(val motivo: String) : EstadoNombre
    data object Comprobando : EstadoNombre
    data object Libre : EstadoNombre
    data object Cogido : EstadoNombre
    data object SinComprobar : EstadoNombre // sin conexión o el servidor falla
}

fun limpiarNombre(escrito: String): String // sin espacios alrededor, sin la @ de delante y en minúsculas

class ComprobadorNombre(
    private val esperar: (ms: Long, accion: () -> Unit) -> Unit,
    private val pedir: (nombre: String, alContestar: (libre: Boolean?) -> Unit) -> Unit, // null: no se pudo
    private val alCambiar: (EstadoNombre) -> Unit
) {
    fun escribir(escrito: String, propio: String? = null)
    fun reintentar()
}
```

- [ ] **Tests** (`esperar` y `pedir` guardan lo que reciben y el test lo dispara):

| Test | Comprueba |
|---|---|
| `preguntaSoloAlDejarDeEscribir` | Tres letras seguidas y luego vencen las tres esperas: una sola petición, con lo último, y la espera es de 400 ms |
| `unaRespuestaViejaNoCuenta` | Pide `ana`, se escribe `ana2`, llega `ana` = libre: no pasa a `Libre` |
| `malEscritoNoPregunta` | `an` da `MalEscrito("Al menos 3 caracteres")`, sin petición |
| `conArrobaMayusculasYEspacioValeIgual` | `" @Jaime "` pregunta por `jaime` |
| `elPropioEstaLibreSinPreguntar` | `escribir("Jaime", propio = "jaime")` da `Libre`, sin petición |
| `sinConexionSePuedeReintentar` | `null` da `SinComprobar`; `reintentar()` pregunta otra vez al momento |

- [ ] Ver que fallan, implementarlo (un contador por cada `escribir`; lo que llegue con otro número se tira) y ver que pasan. `errorNombreUsuario` dice ahora "Al menos 3 caracteres".
- [ ] **En los dos campos:** rueda dentro mientras comprueba; "Está libre"; "Ya está cogido, prueba con otro"; "No se ha podido comprobar" con "Reintentar". `usuario()` usa `limpiarNombre`. Al entrar, "Continuar" solo se activa con `Libre`.
  En Editar perfil, Guardar se apaga solo si el @usuario ha cambiado y no está `Libre`: sin conexión se puede seguir cambiando lo demás.
- [ ] **Cuenta pública**, debajo del @usuario: interruptor apagado, con "Solo quien tú aceptes verá lo que publicas" o "Cualquiera de la comunidad ve lo que publicas". No pide confirmación y se manda en `Entrada(…, publica)`.
- [ ] **En el Xiaomi:** libre, cogido, corto, sin internet, girar a mitad, entrar como pública y como privada, y cambiarlo después en Editar perfil.

### Task 10: El paso de la bienvenida

**Files:** Create `res/layout/page_onboarding_comunidad.xml` · Modify `app/OnboardingActivity.kt`, `app/EntrarComunidadActivity.kt`

**Interfaces — Produces:** `EntrarComunidadActivity.intent(context: Context): Intent`, para quien aún no ha entrado; la que recibe `Estado` se queda.

- [ ] Paso `COMUNIDAD` entre `BIO` y `PERMISOS`: "¿Quieres compartir tus rutas?". Botón de abajo, "Elegir mi @usuario"; en la página, "Ahora no", que pasa al siguiente.
- [ ] Al volver con `RESULT_OK` sigue solo. Si cierra a medias se queda en el paso. Si ya está dentro (ha vuelto atrás), la página dice "Ya estás dentro: @usuario" y el botón, "Continuar".
- [ ] **En el Xiaomi**, con una cuenta nueva: las dos salidas, volver atrás, girar en ese paso y "Saltar". Después, Inicio sale dentro o fuera según lo elegido.

---

## Cierre

### Task 11: Textos, web y guías

**Files:** Modify `res/layout/activity_entrar_comunidad.xml`, `activity_sitios_ocultos.xml`, `app/InicioFragment.kt`, `app/PerfilMoteroActivity.kt`, `templates/normas.html`, `templates/privacidad.html`,
`.claude/skills/diseno-trackify/references/mapa.md`, `distribucion.md` y `aspecto.md` · Test `srv-test/controllers/web/PublicoWebTest.java`

- [ ] **App:**

| Antes | Ahora |
|---|---|
| Sigue a otros moteros y enséñales las rutas que tú elijas. (también en Inicio) | Sigue a otros moteros y enséñales tus rutas. |
| Ninguna ruta se publica sola / Las eliges una a una… | Tú decides quién ve cada ruta / Se publican al guardarlas, menos las que marques como «Solo yo». Las que ya tenías no se publican. |
| Tu cuenta empieza privada / … Se cambia en Ajustes. | Tu cuenta empieza privada / Tus rutas solo las ve quien tú aceptes. Puedes hacerla pública en el paso siguiente. |
| Si no la marcas, se verá dónde empiezan y acaban las rutas que publiques. | Si no la marcas, solo se quitan del mapa los primeros y los últimos 200 m: se verá en qué zona vives. |
| No has marcado ninguno: en lo que publiques se verá dónde empiezan y acaban tus rutas. | No has marcado ninguno: del mapa solo se quitan los primeros y los últimos 200 m. |
| Sus rutas dejarán de salir en Comunidad. | Sus rutas dejarán de salir en Inicio. |

- [ ] **`/privacidad`:** "ninguna ruta se publica sola" pasa a decir que, si entras, las nuevas se publican al guardarlas salvo que elijas «Solo yo», y que las anteriores no; fuera "y kilómetros" de lo que ve cualquier miembro; y los 200 m, en "Tu casa".
  **`/normas`:** "Antes de publicar" pasa a "Antes de guardar". Un test en `PublicoWebTest` que compruebe que `/privacidad` contiene "200 m" y ya no "ninguna ruta se publica sola".
- [ ] `grep -rnE "Publicar ruta|una a una|en Comunidad" AndroidStudio/app/src/main` no devuelve ningún texto que vea el usuario.
- [ ] **Guías:** `mapa.md` (Inicio, Perfil, Guardar, Editar, Ajustes, Bienvenida; fuera Publicar ruta), `distribucion.md` (pestañas, en cuál se abre y Perfil) y `aspecto.md` (Grabar destacado).

### Task 12: Comprobar y dejarlo listo

- [ ] Todos los tests del servidor y de la app, en verde.
- [ ] **En el Xiaomi**, con `trackify-memoria` y tres cuentas (fuera, privada y pública), la lista de "Cómo se comprueba" del diseño: claro, oscuro y letra al 130 %. Comprobar que lo de "Solo yo" no lo ve ninguna de las otras dos.
- [ ] La `v1.7` contra el servidor nuevo: graba, guarda y lista.
- [ ] Mirar en Supabase (solo leer) si `publicacion` tiene filas de antes: su mapa se guardó sin quitar los 200 m. Si las hay, dejar de publicarlas y volver a hacerlo.
- [ ] Revisión del código de la rama y arreglar lo que salga.
- [ ] Actualizar el traspaso, `docs/defensa/notas-memoria.md` y `docs/defensa/estudio-defensa.md`. Puntos nuevos: esperar a que dejes de escribir y tirar respuestas viejas; por qué los 200 m se miden en línea recta; por qué la elección viaja con la ruta sin
  conexión y las antiguas no se publican.
- [ ] Commit único y PR, cuando Jaime lo pida. Después, prueba con dos o tres amigos y versión. Comentarios, campana y Descubrir, con su propio diseño.
