---
name: diseno-trackify
description: >-
  Diseño de la app Android de Trackify (`AndroidStudio/`): cómo se ve (estilo propio "A + B") y dónde va cada
  cosa (distribución, botones, navegación). Usar siempre que se cree, cambie, rediseñe o revise una pantalla,
  layout XML, fragment, activity, diálogo, tema, color, icono o texto de la app, y cuando el usuario diga que
  algo se ve feo, genérico, confuso, desordenado o que no sabe dónde poner algo.
---

# Diseño de Trackify

Trackify tiene que parecer una app de motos hecha por un equipo de diseño, no una plantilla de Material.
Material 3 pone los componentes y la accesibilidad; **el aspecto y la distribución los mandan estas guías**:

- [distribucion.md](./references/distribucion.md): qué va en cada pantalla, en qué orden y dónde están los botones.
- [mapa.md](./references/mapa.md): el sitio exacto de cada botón, ajuste y acción de la app, y ejemplos para lo que venga.
- [aspecto.md](./references/aspecto.md): color, letra, espacios, botones, mapas y gráficas.

Lee las tres antes de tocar una pantalla. Si chocan con lo que ya hay en el código, manda la guía: el código es
el diseño antiguo hasta que se rehaga cada pantalla.

## Antes de poner nada en una pantalla

Vale para cualquier botón, ajuste, dato o aviso, aunque el encargo sea de otra cosa (arreglar un fallo, añadir una función)
y el elemento parezca pequeño.

1. Búscalo en `mapa.md`. Si ya tiene sitio, va ahí y en ninguno más.
2. Si es nuevo, pásalo por las preguntas de `distribucion.md`.
3. Antes de escribir código, dile al usuario en una línea **qué, dónde y por qué regla**: "Compartir va en el ⋯ de la ruta,
   porque se hace con una sola ruta".
4. Al terminar, actualiza `mapa.md` en el mismo commit.

Si la regla y lo que pide el usuario chocan, díselo; si lo mantiene, se hace como dice y se corrige la regla.

## Orden de trabajo

1. **Situación.** Di en una frase qué está haciendo el motero al abrir la pantalla y qué necesita primero. Sale de
   `distribucion.md`, del código y de lo que el usuario ya haya contado (`docs/Posibles mejoras.txt` si está).
   No le pidas al usuario que decida dónde va un botón: propón el sitio y el porqué.
2. **Distribución.** Ordena el contenido por importancia y coloca las acciones según la guía. Quita lo que no
   ayude en esa situación antes de pensar en cómo decorarlo.
3. **Aspecto.** Aplica `aspecto.md`.
4. **Enseñarlo.** En una pantalla nueva o un rediseño, enseña una maqueta (claro y oscuro) y espera el visto bueno
   antes de escribir XML o Kotlin. En un arreglo pequeño basta con decir qué cambia.
5. **Implementar** con las reglas técnicas de abajo.
6. **Revisar** con la lista final, mirando capturas reales del Xiaomi, no el XML.

## Reglas técnicas (XML y Kotlin)

- Vistas XML con `com.google.android.material` 1.10.0; nada de Compose ni componentes que pidan otra versión.
- Colores solo con `?attr/...` o `@color/...`. Todo color nuevo va en `values/colors.xml` y en `values-night/colors.xml`.
- El tema lo pone `TrackifyApp` (`Ajustes.aplicarTema`); ninguna pantalla fija claro u oscuro, salvo el visor y el
  recorte de fotos, que son negros a propósito.
- Los estilos repetidos van en `styles` (`Widget.Trackify.*`, `TextAppearance.Trackify.*`), no copiados en cada layout.
- Diálogos con `MaterialAlertDialogBuilder` y `marcarDestructivo()` / `marcarPrincipal()` (`Dialogos.kt`).
- Campos con `TextInputLayout`; el error, debajo del campo.
- Números que cambian en directo con `android:fontFeatureSettings="tnum"`.
- Respetar las barras del sistema con `ViewCompat.setOnApplyWindowInsetsListener`.
- Zonas táctiles de 48dp o más, `contentDescription` en todo icono que se pulse y contraste de texto de 4,5:1.
- Compilar con `cd AndroidStudio; .\gradlew.bat assembleDebug`.

## Revisión final

Mira la captura y responde. Un "no" se arregla antes de enseñarla.

- [ ] ¿Cada botón está donde dice `mapa.md`, y el mapa está al día?
- [ ] ¿Se sabe en un segundo cuál es el dato o la acción importante?
- [ ] ¿Hay un solo botón principal, abajo?
- [ ] Si tapas el logo y los textos, ¿sigue pareciendo una app de motos (trazada, mapa, inclinación)?
- [ ] ¿Cada tarjeta es una cosa entera, sin borde y sin otra tarjeta dentro?
- [ ] ¿Cada color significa algo: azul en lo que se toca o está elegido, y los de inclinación solo en inclinación?
- [ ] ¿Lo entiende alguien que nunca ha usado la app, sin jerga?
- [ ] ¿Están hechos los estados cargando, vacío, error y sin conexión?
- [ ] ¿Se ve bien en claro, en oscuro y con la letra del sistema al 130 %?
