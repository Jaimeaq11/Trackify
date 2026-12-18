# Catálogo Material Design 3 de Trackify

Referencia del sistema visual existente en `AndroidStudio/app/src/main/res/`.

## 1. Dependencia base
Definida en `AndroidStudio/gradle/libs.versions.toml`:
- `com.google.android.material:material:1.10.0` (`libs.material`)
- Tema padre: `Theme.Material3.DayNight.NoActionBar` (`values/themes.xml`); los colores claros van en `values/colors.xml` y los oscuros en `values-night/colors.xml`

## 2. Tokens de color definidos en `colors.xml` y `themes.xml`

| Rol semántico (`?attr/...`) | Recurso en `colors.xml` | Oscuro | Claro | Uso recomendado en Trackify |
| :--- | :--- | :--- | :--- | :--- |
| `colorPrimary` | `md_theme_primary` | `#38BDF8` | `#0369A1` | CTAs principales, ángulo de tumbada, indicador activo |
| `colorOnPrimary` | `md_theme_onPrimary` | `#062638` | `#FFFFFF` | Texto/iconos sobre botones Filled |
| `colorPrimaryContainer` | `md_theme_primaryContainer` | `#0C4A6E` | `#E0F2FE` | Badges destacados, selección activa |
| `colorOnPrimaryContainer` | `md_theme_onPrimaryContainer` | `#E0F2FE` | `#0C4A6E` | Texto/iconos sobre `colorPrimaryContainer` |
| `colorSecondary` | `md_theme_secondary` | `#34D399` | `#047857` | Estado conectado / OK / velocidad |
| `colorOnSecondary` | `md_theme_onSecondary` | `#032E20` | `#FFFFFF` | Contenido sobre `colorSecondary` |
| `colorSecondaryContainer` | `md_theme_secondaryContainer` | `#064E3B` | `#D1FAE5` | Contenedores de estado positivo / tonal |
| `colorOnSecondaryContainer` | `md_theme_onSecondaryContainer` | `#D1FAE5` | `#064E3B` | Texto sobre `colorSecondaryContainer` |
| `colorError` | `md_theme_error` | `#F87171` | `#B91C1C` | Errores de validación, finalizar/cerrar sesión destructivo |
| `colorOnError` | `md_theme_onError` | `#450A0A` | `#FFFFFF` | Texto sobre `colorError` |
| `colorSurface` | `md_theme_surface` | `#0B1120` | `#F8FAFC` | Fondo raíz de pantallas y `AppBarLayout` |
| `colorOnSurface` | `md_theme_onSurface` | `#F1F5F9` | `#0F172A` | Títulos y texto principal |
| `colorSurfaceVariant` | `md_theme_surfaceVariant` | `#1E293B` | `#E2E8F0` | Variantes de fondo / chips |
| `colorOnSurfaceVariant` | `md_theme_onSurfaceVariant` | `#94A3B8` | `#475569` | Subtítulos, labels de métricas, iconos secundarios |
| `colorSurfaceContainerLowest` | `md_theme_surfaceContainerLowest` | `#070B14` | `#FFFFFF` | Cajas hundidas / áreas de contraste bajo |
| `colorSurfaceContainerLow` | `md_theme_surfaceContainerLow` | `#0F172A` | `#F3F6FA` | Contenedores de nivel bajo |
| `colorSurfaceContainer` | `md_theme_surfaceContainer` | `#162032` | `#EEF2F7` | Tarjetas estándar (`MaterialCardView`), `BottomNavigationView` |
| `colorSurfaceContainerHigh` | `md_theme_surfaceContainerHigh` | `#1E293B` | `#E2E8F0` | Tarjetas destacadas, diálogos |
| `colorSurfaceContainerHighest` | `md_theme_surfaceContainerHighest` | `#283548` | `#D5DDE8` | Elementos interactivos elevados |
| `colorOutline` | `md_theme_outline` | `#475569` | `#64748B` | Bordes de `TextInputLayout` / botones Outlined |
| `colorOutlineVariant` | `md_theme_outlineVariant` | `#334155` | `#CBD5E1` | Trazos de `MaterialCardView` (`1dp`) y `MaterialDivider` |

## 3. Patrones de referencia ya implementados en el repo

- **Navegación principal**: [activity_main.xml](../../../../AndroidStudio/app/src/main/res/layout/activity_main.xml) + [bottom_nav_menu.xml](../../../../AndroidStudio/app/src/main/res/menu/bottom_nav_menu.xml) (`FragmentContainerView` + `BottomNavigationView` con `ActiveIndicator`).
- **Pantalla de telemetría (cards, botones tonales/outlined, métricas tabulares)**: [fragment_telemetria.xml](../../../../AndroidStudio/app/src/main/res/layout/fragment_telemetria.xml).
- **Ítem de lista de historial**: [item_ruta.xml](../../../../AndroidStudio/app/src/main/res/layout/item_ruta.xml) (`MaterialCardView`, `MaterialDivider`, `TextAppearance.Material3.*`, `fontFeatureSettings="tnum"`).
- **Flujo Onboarding (`ViewPager2` + `LinearProgressIndicator`)**: [activity_onboarding.xml](../../../../AndroidStudio/app/src/main/res/layout/activity_onboarding.xml) y páginas `page_onboarding_*.xml`.
- **Diálogos programáticos con inputs M3**: `MaterialAlertDialogBuilder` en [TelemetriaFragment.kt](../../../../AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/TelemetriaFragment.kt) y [AjustesActivity.kt](../../../../AndroidStudio/app/src/main/java/com/example/trackifyandroidstudio/AjustesActivity.kt).
