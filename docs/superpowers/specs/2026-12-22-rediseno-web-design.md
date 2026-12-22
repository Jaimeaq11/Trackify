# Rediseño de la web (22/12/2026)

## Intención
Que la web sea el mismo diseño que la app ("A + B": blanco y negro, Figtree, trazada coloreada) y la sala de revisión de las
rutas: mapa y gráfica a la vez, filtros, fotos y récords. Las reglas completas están en la skill `diseno-web-trackify`
(aspecto, distribución y `mapa-web.md`); este documento solo recoge el plan.

## Objetivos / no objetivos
- Objetivo: una sola identidad en app, web y landing; web ligera en el portátil; claro y oscuro.
- No objetivo: funciones nuevas que la app no tenga (salvo la página Ajustes con el tema) ni tocar rutas, campos de
  formulario o backend.
- Antiobjetivo: que parezca plantilla (tarjetas iguales, degradados, azul de marca, aurora).

## Enfoques considerados
1. **Cimientos primero y luego página a página** (elegido): se cambian variables, letra y componentes base de golpe, así las
   26 páginas ya adoptan el estilo y después se rehace la distribución de cada una con su maqueta.
2. Página a página con CSS propio: dejaría dos sistemas de variables conviviendo, que la skill prohíbe.

## Fases (rama `feature/rediseno-web`, un solo PR al final)
1. Cimientos: `trackify.css` reescrito (variables claro/oscuro, Figtree, sin capa visual ni `backdrop-filter`), cabecera de 72px
   y menú de cuenta, tema guardado en el navegador (`localStorage.tema`), fuera los efectos de ratón de `trackify.js`.
2. Cuenta: login, registro, recuperar, restablecer, verificar y bienvenida (una columna de 420px; se quita el panel lateral).
3. Piloto: Panel, Rutas, Detalle de ruta (con visor de fotos), Mapa, Motos, Perfil y Ajustes (tema, cuenta, acerca de).
4. Admin: tablas sin cajas y "Zona de riesgo" en las fichas.
5. Landing: la última; necesita capturas reales de la app. En las fases 1–4 queda en un estado provisional sin efectos.

Antes de cada página nueva, maqueta en claro y oscuro y visto bueno. Al terminar cada fase, `mapa-web.md` al día.

## Decisiones técnicas
- Tema: sigue al sistema; `data-tema="claro|oscuro"` en `<html>` lo fuerza (se aplica en el `<head>` antes de pintar).
- Se anima solo `transform` y `opacity`; `prefers-reduced-motion` deja todo en su estado final.
- Los colores de inclinación y el mapa Leaflet cambian con el tema (filtro de invertir solo en oscuro).
- Para ver la web sin Supabase: configuración `trackify-memoria` de `.claude/launch.json` (H2 en memoria con las propiedades
  de los tests; entra `admin@gmail.com`).
