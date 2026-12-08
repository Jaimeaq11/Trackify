---
name: git-commit
description: >-
  Guides how to write git commit messages following the repository's personal
  commit convention. Use whenever the user asks to create a commit, draft a
  commit message, or commit staged/unstaged changes in this project.
---

# Redacción de commits en Trackify

Redacta todos los mensajes de commit siguiendo exactamente el estilo personal usado en el historial de este repositorio.

## Estructura obligatoria

```text
commit <N>:

<cuerpo del commit>
```

1. **Título (`commit <N>:`)**:
   - Siempre en minúsculas, con la palabra `commit`, un espacio, el número secuencial `<N>` y dos puntos (`:`).
   - No uses prefijos de Conventional Commits (`feat:`, `fix:`, `chore:`, etc.).
   - Si se rehace un commit anterior que salió mal, se puede usar `commit <N> (otra vez):`.
2. **Línea en blanco**:
   - Deja siempre una línea vacía entre `commit <N>:` y el cuerpo del mensaje.
3. **Cuerpo del mensaje**:
   - Escrito en **español**, con tono natural, directo y sin formalismos innecesarios.
   - Usa viñetas con guion (`- `) en minúscula al principio de cada línea.
   - Si hay **un solo cambio principal**, usa una única viñeta `- ...` o un párrafo breve y directo.
   - Si hay **varios cambios**, usa una lista de viñetas `- ...` (opcionalmente encabezada por `Implementado:` cuando sean funcionalidades nuevas).
   - Describe de forma práctica qué se ha hecho (pantallas, endpoints, lógica, archivos/clases relevantes o estado si algo queda en progreso).

## Flujo de trabajo antes de hacer commit

1. **Obtener el siguiente número `<N>`**:
   Ejecuta `git log -n 15 --oneline` y busca el último commit con formato `commit <N>:`. El nuevo commit será `<N + 1>`.
   - Ten en cuenta que puede haber commits intermedios sin número (como merges o unificaciones de repo); ignóralos al contar y continúa desde el último `commit <N>:` (por ejemplo, tras `commit 7:` y un commit de unificación vino `commit 9:` o `commit 10:`, así que toma siempre el número más alto reciente + 1).
2. **Revisar los cambios**:
   Ejecuta `git status` y `git diff --cached` (o `git diff` si aún no hay nada en stage) para listar con precisión lo que se va a incluir en el commit.
3. **Redactar el mensaje** siguiendo las reglas anteriores y ejecutar `git commit` (o mostrarlo al usuario si solo pidió el texto).

## Ejemplos reales del repositorio

Un único cambio:
```text
commit 9:

- realizado JWT para autenticacion de usuario en la app movil
```

Varios cambios agrupados:
```text
commit 10:

Implementado:
- pantalla historial de rutas en movil
- login y registro y cerrar sesion en movil
- introducir nombre de la ruta al finalizar
```

Varios puntos sueltos o en progreso:
```text
commit 5:

- he cambiado el application.properties para que no me roben la contraseña de la bd en github

- en progreso con el login y el sign up
```
