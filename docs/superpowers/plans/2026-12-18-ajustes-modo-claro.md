# Ajustes y modo claro — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Modo claro/oscuro con interruptor y pantalla de Ajustes propia.

**Architecture:** Colores en `values/` (claro) y `values-night/` (oscuro) con un único tema DayNight. `Ajustes` guarda las preferencias y `TrackifyApp` aplica el tema al arrancar. `AjustesActivity` recoge las filas que estaban en Perfil.

**Tech Stack:** Kotlin, AppCompat 1.6.1, Material 1.10.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-18-ajustes-modo-claro-design.md`

## Global Constraints

- Sin dependencias nuevas. Modo oscuro por defecto.
- Se prueba en el emulador: en el Xiaomi sigue la `v1.4` para la prueba en moto.
- Commits `commit <N>:` sin `Co-Authored-By`; el cambio de versión de `build.gradle.kts` no entra en esta rama.

## Review Focus

1. Cambiar de tema desde Perfil: al volver sigue Perfil, sin otra pestaña encima (emulador).
2. Cambiar de tema grabando: la ruta y el cronómetro siguen (emulador).
3. Cambiar de tema mientras se sube una ruta: no se puede guardar dos veces (`GrabacionRuta.subiendo`).
4. Cerrar sesión: el tema elegido se mantiene (preferencias aparte).
5. Móvil en claro con la app en oscuro: sin pantallazo blanco al abrir (`setApplicationNightMode` en Android 12+).

### Task 1: Tema claro

**Files:** `values/colors.xml`, `values-night/colors.xml` (nuevo), `values/themes.xml`, `values-night/themes.xml` (se borra, duplicado), `ColorTumbada.kt`, `MedidorInclinacion.kt`, `MapaRutaHelper.kt`, `TelemetriaFragment.kt`, `fragment_telemetria.xml`; test `ColorTumbadaTest.kt`.

**Produces:** `ColorTumbada.argb(grados: Double, oscuro: Boolean = true): Int`, `ColorTumbada.colores(oscuro: Boolean): List<Int>`, `Ajustes.temaOscuro(context): Boolean`.

- [ ] Test `enClaroUsaTonosMasOscuros`: 0° `#15803D`, 22° `#B7791F`, 38° `#EA580C`, 70° `#DC2626`; verlo fallar, implementar, verlo pasar.
- [ ] Paletas, tema `Theme.Material3.DayNight.NoActionBar`, mapa sin filtro en claro.

### Task 2: Preferencias y cambio de tema seguro

**Files:** `Ajustes.kt` (nuevo), `TrackifyApp.kt`, `MainActivity.kt`, `GrabacionRuta.kt`, `TelemetriaFragment.kt` y las activities con `MODE_NIGHT_YES` (se quita la línea).

**Produces:** `Ajustes.modoOscuro/guardarModoOscuro`, `pantallaEncendida/guardarPantallaEncendida`, `aplicarTema(context)`; `GrabacionRuta.subiendo: Boolean`.

- [ ] Preferencias en `trackify_ajustes`; tema aplicado en `TrackifyApp.onCreate`.
- [ ] `MainActivity` toma como activo el fragment que no está oculto; `subiendo` pasa a `GrabacionRuta`.

### Task 3: Pantalla de Ajustes

**Files:** `AjustesActivity.kt`, `activity_ajustes.xml`, iconos (nuevos), `PerfilFragment.kt`, `fragment_perfil.xml`, `menu_perfil.xml`, `AndroidManifest.xml`.

- [ ] Mover calibrar, cerrar sesión y eliminar cuenta; añadir el resto de filas de la spec.
- [ ] `testDebugUnitTest assembleDebug lintDebug` y recorrido en el emulador en claro y oscuro.
- [ ] Actualizar traspaso, skill `android-material3` y `docs/defensa/estudio-defensa.md`; commit y push.
