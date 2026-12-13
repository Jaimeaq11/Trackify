# Trackify (TFG) – Instrucciones para Claude

Contexto completo del proyecto (idea, arquitectura, pendientes): @traspaso-trackify.md

## Cómo trabajo
- **Lo primero de cada chat, antes que cualquier tarea**: renombrarlo (`set_session_title`, `session_id: "self"`) con el color del equipo delante de un título corto del tema, sin comentarlo. 🟠 portátil (`LENOVOJAIME`), 🔵 sobremesa (`DESKTOP-6JUEDSB`); si es otro equipo, preguntar. El hook `SessionStart` dice el equipo; si no llega, `hostname`. Ejemplo: `🟠 Verificación de correo`.
- Respuestas al grano, tono cercano e informal, en español.
- Enfoque MVP: que el flujo principal funcione antes de añadir complejidad. Nada de sobreingeniería.
- **Antes de editar archivos**: explicar qué archivos se van a tocar y por qué, esperar mi confirmación y avanzar archivo por archivo.
- Leer siempre el archivo real antes de editarlo (el documento de traspaso puede estar desfasado respecto al código).
- Al terminar una tarea que cambie funcionalidades o el estado del proyecto, actualizar `traspaso-trackify.md` sin preguntar: reflejar el estado actual (hecho, pendiente, siguientes pasos), sin añadir historial ni detalles que ya estén en los commits.
- Al tocar UI Android (layouts, fragments, activities, temas en `AndroidStudio/`) seguir la skill `android-material3` (`.claude/skills/android-material3/`).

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
- Se trabaja directamente sobre `master` y se hace push a `origin` (`github.com/Jaimeaq11/Trackify`).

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
