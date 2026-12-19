---
name: android-material3
description: >-
  Guides the design, implementation, and refactoring of Material Design 3 (M3) UI
  screens, layouts, themes, dialogs, and components in the Trackify Android Studio
  application (`AndroidStudio/`). Use whenever the user asks to create, update,
  style, or audit Android XML layouts, fragments, activities, navigation, or Material 3
  theming in this project.
---

# Implementación de Material Design 3 en Trackify (Android Studio)

Aplica Material Design 3 (M3) de forma consistente en la app móvil (`AndroidStudio/`) usando el sistema de vistas XML y **Material Components for Android** (`com.google.android.material:material:1.10.0`).

Consulta [trackify-m3-catalog.md](./references/trackify-m3-catalog.md) para ver la paleta exacta de tokens, estilos y patrones de componentes ya definidos en el proyecto.

Consulta [trackify-ux-patterns.md](./references/trackify-ux-patterns.md) para saber **dónde va cada cosa y cómo se comporta** (jerarquía de acciones, navegación, estados, mapa de pantallas de Trackify), siguiendo cómo lo hacen apps profesionales reales.

## Flujo de trabajo

### 0. Diseñar la experiencia antes de tocar código
1. Lee [trackify-ux-patterns.md](./references/trackify-ux-patterns.md) y ubica la pantalla en el mapa de pantallas de Trackify.
2. Si es una pantalla nueva o un rediseño, presenta el **mini-brief** (cómo se llega, contenido, acciones y su ubicación, estados, referencia real) y espera la confirmación del usuario antes de implementar.
3. Si la petición contradice la guía UX, avisa y propón la alternativa profesional.

### 1. Auditar el contexto actual antes de editar
1. Revisa [themes.xml](../../../AndroidStudio/app/src/main/res/values/themes.xml) y [colors.xml](../../../AndroidStudio/app/src/main/res/values/colors.xml) para usar únicamente tokens M3 existentes (`?attr/color*`), salvo que necesites añadir un rol semántico nuevo: el rol en `values/themes.xml` y su color en `values/colors.xml` (claro) y `values-night/colors.xml` (oscuro).
2. Comprueba cómo maneja la pantalla las barras del sistema (`ViewCompat.setOnApplyWindowInsetsListener` en `MainActivity.kt`) y la navegación actual (`BottomNavigationView` + `FragmentContainerView` o `Activity` independiente).
3. No fijes el modo claro/oscuro en las `Activity`: lo aplica `TrackifyApp` con `Ajustes.aplicarTema` según el interruptor de Ajustes (tema único `Theme.Material3.DayNight.NoActionBar`). Al cambiarlo Android rehace las pantallas, así que no guardes en ellas estado que no se pueda perder.

### 2. Reglas de implementación Material Design 3 (XML y Kotlin)

#### Color y Jerarquía de Superficies (Surface Roles)
- **Prohibido usar colores hexadecimales hardcodeados** (`#FFFFFF`, `#000000`, etc.) en layouts o drawables cuando exista un token semántico M3.
- Usa atributos de tema (`?attr/...`) para soportar tematización consistente:
  - Fondo de pantalla / `AppBarLayout`: `?attr/colorSurface`
  - Contenedores de navegación y tarjetas estándar: `?attr/colorSurfaceContainer`
  - Contenedores elevados o destacados (p. ej. tarjetas de telemetría principal, modales): `?attr/colorSurfaceContainerHigh` o `?attr/colorSurfaceContainerLow` según jerarquía
  - Texto principal e iconos: `?attr/colorOnSurface`
  - Subtítulos, etiquetas secundarias y placeholders: `?attr/colorOnSurfaceVariant`
  - Bordes y divisores sutiles: `?attr/colorOutlineVariant` (y `?attr/colorOutline` para bordes interactivos)
  - Acento principal (marca/telemetría): `?attr/colorPrimary` / `?attr/colorOnPrimary` / `?attr/colorPrimaryContainer`
  - Acento secundario (confirmación/estado activo): `?attr/colorSecondary` / `?attr/colorSecondaryContainer`
  - Destructivo / desconexión / error: `?attr/colorError` / `?attr/colorOnError`

#### Tipografía (`TextAppearance.Material3.*`)
- Especifica siempre `android:textAppearance="@style/TextAppearance.Material3.<Rol>"` en lugar de tamaños arbitrarios sueltos, ajustando solo si un display numérico lo requiere:
  - Títulos de `MaterialToolbar`: `TitleLarge`
  - Títulos de sección / tarjeta ("Métricas", "Fotos"…): `@style/TextAppearance.Trackify.Seccion` con `?attr/colorOnSurface`, sin mayúsculas
  - Etiquetas pequeñas de un dato en mayúsculas (`letterSpacing="0.08"`, p. ej. "DISTANCIA"): `LabelSmall`
  - Cuerpo principal: `BodyMedium`; descripciones secundarias: `BodySmall`
  - Valores numéricos en tiempo real (velocidad, inclinación, tiempo, fechas): añade `android:fontFeatureSettings="tnum"` para evitar saltos horizontales al actualizarse.

#### Componentes M3 obligatorios
Usa siempre las variantes M3 en lugar de widgets legacy de `android.widget.*` o `androidx.appcompat.widget.*`:
- **Tarjetas**: `com.google.android.material.card.MaterialCardView` con `app:cardElevation="0dp"`, `app:strokeWidth="1dp"`, `app:strokeColor="?attr/colorOutlineVariant"` y `app:cardCornerRadius="20dp"` (o `16dp` en elementos compactos).
- **Botones**: `com.google.android.material.button.MaterialButton` con estilos explícitos según jerarquía de acción:
  - Acción principal: estilo por defecto (Filled) con `app:cornerRadius="12dp"` o `"16dp"`
  - Acción media / conexión BLE: `@style/Widget.Trackify.Button.Tonal` (verde, con borde en modo claro)
  - Acción secundaria / calibración: `@style/Widget.Material3.Button.OutlinedButton`
  - Acción terciaria / cancelar / saltar: `@style/Widget.Material3.Button.TextButton`
- **Campos de texto**: `TextInputLayout` (`@style/Widget.Material3.TextInputLayout.OutlinedBox` o `OutlinedBox.ExposedDropdownMenu` para selectores) + `TextInputEditText` / `MaterialAutoCompleteTextView`.
- **Barras superiores**: `AppBarLayout` (`app:elevation="0dp"`) + `MaterialToolbar`.
- **Navegación inferior**: `BottomNavigationView` con `app:itemActiveIndicatorStyle="@style/Widget.Material3.BottomNavigationView.ActiveIndicator"`.
- **Indicadores de carga y divisores**: `LinearProgressIndicator` / `CircularProgressIndicator` y `com.google.android.material.divider.MaterialDivider`.
- **Diálogos**: `MaterialAlertDialogBuilder(requireContext())` en lugar de `AlertDialog.Builder`. Tras `.show()`, `.marcarDestructivo()` (rojo) para lo que hace perder algo y `.marcarPrincipal()` (relleno) si hay tres botones (`Dialogos.kt`).
- **Accesibilidad táctil**: altura mínima de `48dp` en botones, inputs y filas clicables.

### 3. Validación tras los cambios
1. **Auditoría rápida de XML**: comprueba que en los layouts tocados no queden colores `#...` literales, `android.app.AlertDialog`, `EditText` sin `TextInputLayout`, ni `Button` sin `MaterialButton` (o estilo M3).
2. **Sincronía claro/oscuro**: todo color de tema o de tumbada que haya en `values/colors.xml` tiene que estar también en `values-night/colors.xml`; mira la pantalla en los dos modos.
3. **Compilación**: ejecuta Gradle desde `AndroidStudio/` para confirmar que los recursos XML y referencias Kotlin compilan sin errores:
   ```powershell
   cd AndroidStudio; .\gradlew.bat assembleDebug
   ```
   Si el entorno no tiene SDK/red disponible, indícalo explícitamente y valida al menos la sintaxis XML y referencias `@id` / `@style` / `?attr`.
