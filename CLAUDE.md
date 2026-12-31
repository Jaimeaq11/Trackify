# Trackify (TFG) – Instrucciones para Claude

Contexto completo del proyecto (idea, arquitectura, pendientes): @traspaso-trackify.md

## Cómo trabajo
- **Lo primero de cada chat, antes que cualquier tarea**: renombrarlo (`set_session_title`, `session_id: "self"`) con el color del equipo delante de un título corto del tema, sin comentarlo. 🟠 portátil (`LENOVOJAIME`), 🔵 sobremesa (`DESKTOP-6JUEDSB`); si es otro equipo, preguntar. El hook `SessionStart` dice el equipo; si no llega, `hostname`. Ejemplo: `🟠 Verificación de correo`.
- Respuestas al grano, tono cercano e informal, en español.
- Enfoque MVP: que el flujo principal funcione antes de añadir complejidad. Nada de sobreingeniería.
- **Antes de editar archivos**: explicar qué archivos se van a tocar y por qué, esperar mi confirmación y avanzar archivo por archivo.
- **Sé crítico con lo que propongo, no me des la razón por defecto.** Cuando proponga algo sobre cómo funciona o se ve la app o la web (función, pantalla, texto, ajuste, valor por defecto), antes de aceptarlo o ponerte con ello:
  1. Mira cómo lo hacen las apps de referencia: **Hevy, Strava, Instagram y TikTok**; si es de rutas o motos, también Komoot, REVER o Calimoto. Lo ya averiguado está en `docs/superpowers/specs/2026-12-31-red-social-design.md` ("Cómo lo hacen otras"); si no basta, búscalo o míralo en el Xiaomi (solo mirar).
  2. Empieza la respuesta con el veredicto: **tiene sentido**, **a medias** o **no lo haría**, qué hace cada una (en una línea) y qué harías tú. Si va en contra de ellas, dilo claro aunque ya lo haya decidido yo.
  3. No inventes lo que hace una app: di qué has comprobado y qué no. Copiarlas tampoco es obligatorio: si Trackify tiene un motivo para ser distinta (velocidad, tu casa, edad), dilo.
  4. La última palabra es mía. Los arreglos de fallos y lo que no tenga equivalente en esas apps no necesitan comparación.
- Leer siempre el archivo real antes de editarlo (el documento de traspaso puede estar desfasado respecto al código).
- Al terminar una tarea que cambie funcionalidades o el estado del proyecto, actualizar `traspaso-trackify.md` sin preguntar: reflejar el estado actual (hecho, pendiente, siguientes pasos), sin añadir historial ni detalles que ya estén en los commits.
- Al tocar UI Android (layouts, fragments, activities, temas en `AndroidStudio/`) seguir la skill `diseno-trackify` (`.claude/skills/diseno-trackify/`).
- Ningún botón, ajuste o dato nuevo en la app sin mirar antes su sitio en `.claude/skills/diseno-trackify/references/mapa.md` y decirme dónde va y por qué. Al terminar, actualizar ese mapa en el mismo commit.
- Al tocar la web (plantillas, `trackify.css`, `trackify.js`, landing o admin en `TrackifyBackend/`) seguir la skill `diseno-web-trackify` (`.claude/skills/diseno-web-trackify/`). Lo mismo con los botones nuevos: mirar antes su sitio en `references/mapa-web.md`, decirme dónde va y por qué, y actualizar ese mapa en el mismo commit.

## Convención de commits

Formato obligatorio:

```text
commit <N>:

<cuerpo del commit>
```

- **Título**: `commit <N>:` en minúsculas, con el número secuencial y dos puntos. Nada de `feat:`, `fix:`, `chore:`… Si se rehace uno que salió mal: `commit <N> (otra vez):`.
- **Línea en blanco** siempre entre el título y el cuerpo.
- **Cuerpo** en español, tono natural y directo, con viñetas `- ` en minúscula:
  - un solo cambio → una viñeta o un párrafo breve;
  - varios cambios → lista de viñetas, opcionalmente encabezada por `Implementado:` si son funcionalidades nuevas.
  - Describir de forma práctica qué se ha hecho (pantallas, endpoints, lógica, clases, o si algo queda en progreso).
- Sin línea `Co-Authored-By`.
- Commits y push a `origin` (`github.com/Jaimeaq11/Trackify`).

## Ramas y PRs

- `master` es lo que despliega Render. Los cambios pequeños (arreglos rápidos, traspaso, `.gitignore`, configuración…) van directamente a `master`.
- Las funcionalidades grandes, que llevan varios commits o días, van en su rama creada desde `master` al día: `feature/<tema>` (p. ej. `feature/modo-movil`) o `fix/<tema>`. Nombres en minúscula y con guiones.
- Dentro de la rama los commits siguen la convención `commit <N>:` de siempre.
- Al terminar: push de la rama y PR a `master` con `gh pr create`. Título corto y en español; cuerpo con qué hace, cómo se ha probado y lo que quede pendiente.
- El PR lanza el workflow `.github/workflows/tests-backend.yml` (tests del backend en GitHub Actions). Solo se fusiona con los tests en verde y con mi OK.
- Fusionar con *merge commit* (`gh pr merge --merge --delete-branch`), no con squash ni rebase, para que los `commit <N>:` sigan en el historial. Después, `git checkout master` y `git pull`.
- Si hay una rama abierta, los cambios pequeños que tengan que ver con ella (como el traspaso) van en esa rama.

Antes de commitear:
1. `git log -n 15 --oneline` y coger el número `commit <N>:` más alto + 1 (ignorar commits sin número, como merges o la unificación del repo).
2. Revisar `git status` y `git diff` para describir con precisión lo que entra.
3. Comprobar que no se suben secretos (las credenciales van en variables de entorno, nunca en `application.properties`).

Ejemplos reales:

```text
commit 9:

- realizado JWT para autenticacion de usuario en la app movil
```

```text
commit 10:

Implementado:
- pantalla historial de rutas en movil
- login y registro y cerrar sesion en movil
- introducir nombre de la ruta al finalizar
```

```text
commit 5:

- he cambiado el application.properties para que no me roben la contraseña de la bd en github

- en progreso con el login y el sign up
```
