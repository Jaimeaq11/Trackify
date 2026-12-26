---
name: diseno-web-trackify
description: >-
  Diseño de la web de Trackify (`TrackifyBackend/src/main/resources/templates` y `static/`): landing, parte del
  piloto (panel, rutas, detalle, mapa, motos, perfil, ajustes) y panel de administración. Cómo se ve (el mismo
  estilo "A + B" que la app) y dónde va cada cosa en escritorio. Usar siempre que se cree, cambie, rediseñe o
  revise una plantilla Thymeleaf, `trackify.css`, `trackify.js`, una página, un botón, un diálogo, un color, un
  icono o un texto de la web, y cuando el usuario diga que la web se ve lenta, genérica, recargada o desordenada.
---

# Diseño de la web de Trackify

La web es la **sala de revisión** de la app: el piloto graba en el móvil y aquí revive la ruta en grande, con
mapa y gráfica a la vez, filtros, fotos y récords. Además tiene el panel de admin y la landing, que es el escaparate.
No graba ni inventa funciones que la app no tenga.

## Una sola identidad

**App, web y landing son el mismo diseño.** Si un color, una letra o una forma cambia en una, cambia en las tres. Quien
viene de la app no debe marearse al pasar a la web. Decidido con Jaime el 21/12/2026:

- Estilo "A + B" con la trazada coloreada, en claro y en oscuro. **Desde el 22/12/2026 vuelven el azul del logo y las
  tarjetas** (decidido en la app, rama `feature/rediseno-app-2`): el azul dice qué se toca o está elegido, y la inclinación
  tiene sus cuatro colores. El azul marino con brillos, cristal y aurora de la web antigua sigue retirado.
- La landing no es otro estilo: es **el mismo estilo a lo grande** (letra enorme, más aire, medidor animado, trazada que
  se dibuja). Cambia la composición, no la paleta.
- Que la web se parezca a la app no es un fallo, es la intención. No se "mejora" separándola.

Las guías:

- [aspecto-web.md](./references/aspecto-web.md): lo propio del aspecto en la web. **Parte de** [`aspecto.md` de la app](../diseno-trackify/references/aspecto.md), que manda en colores, letra, espacio, mapas y gráficas.
- [distribucion-web.md](./references/distribucion-web.md): situaciones, navegación y qué va en cada página, incluido el admin.
- [mapa-web.md](./references/mapa-web.md): el sitio exacto de cada botón, ajuste y acción de la web.

Lee las tres, y `aspecto.md` de la app, antes de tocar una página. Si chocan con lo que hay en el código, manda la guía:
el código es el diseño antiguo hasta que se rehaga cada página.

Maquetas aprobadas (dashboard y landing, en claro y oscuro): <https://claude.ai/artifact/WGMaPsJcnJZCj7ZvmTmtL9>.

## Antes de poner nada en una página

Vale para cualquier botón, ajuste, dato o aviso, aunque el encargo sea de otra cosa y el elemento parezca pequeño.

1. Búscalo en `mapa-web.md`. Si ya tiene sitio, va ahí y en ninguno más.
2. Si es nuevo, pásalo por las preguntas de `distribucion-web.md`. Si es algo que también existe en la app, tiene que estar
   en el mismo sitio lógico (mira `diseno-trackify/references/mapa.md`) y llamarse igual.
3. Antes de escribir código, dile al usuario en una línea **qué, dónde y por qué regla**: "Exportar va en el ⋯ de la ruta,
   porque se hace con una sola ruta".
4. Al terminar, actualiza `mapa-web.md` en el mismo commit.

Si la regla y lo que pide el usuario chocan, díselo; si lo mantiene, se hace como dice y se corrige la regla.

## Orden de trabajo

1. **Situación.** Qué está haciendo el piloto (o el admin) al abrir la página y qué necesita primero. Sale de
   `distribucion-web.md`. No le pidas al usuario que decida dónde va un botón: propón el sitio y el porqué.
2. **Distribución.** Ordena por importancia y coloca las acciones según la guía. Quita lo que no ayude antes de decorar.
3. **Aspecto.** Aplica `aspecto-web.md` y, por debajo, el `aspecto.md` de la app.
4. **Enseñarlo.** En una página nueva o un rediseño, enseña una maqueta (claro y oscuro) y espera el visto bueno antes de
   escribir plantilla o CSS. En un arreglo pequeño basta con decir qué cambia.
5. **Implementar** con las reglas técnicas de abajo.
6. **Revisar** con la lista final, mirando la página real en el navegador (escritorio y ancho de móvil), no el HTML.

## Reglas técnicas (Thymeleaf, CSS, JS)

- Plantillas en `templates/` con los fragmentos de `fragments/layout.html` (`head`, `iconos`, `cabecera`, `admin-nav`,
  `avisos`, `scripts`). Una pieza que se repite es un fragmento, no copia y pega.
- Todo el color sale de variables CSS en `:root` de `trackify.css`, con su versión para modo claro. Nada de colores
  sueltos en el HTML ni `style=""` para el aspecto (sí para valores calculados, como `--i` de las animaciones).
- Modo claro y oscuro: sigue el del sistema y se puede cambiar en Ajustes de la web; se guarda en el navegador. Ninguna
  página fija uno solo.
- Letra **Figtree**, una sola familia (sustituye a Inter y Space Grotesk). Cargarla una vez en `head`.
- Iconos: el sprite `#i-...` de `layout.html`, de línea, trazo 2. Un icono, un significado: la moto es para motos y el chip
  para el dispositivo.
- Rendimiento primero (la web ya fue pesada en el portátil): nada de `backdrop-filter`, aurora ni sombras grandes animadas;
  animar solo `transform` y `opacity`; nada que se repinte en cada movimiento del ratón.
- JS en `trackify.js` y específicos (`ruta.js`, `mapa.js`…); sin librerías nuevas sin avisar. Mapas con Leaflet y
  de fondo el estilo propio de OpenFreeMap (`ponerFondo` en `mapa-comun.js`), el mismo que en la app.
- Accesibilidad: foco visible, zonas pulsables de 44px o más, `aria-label` en todo icono que se pulse, contraste de texto
  de 4,5:1, `prefers-reduced-motion` respetado.
- Responsive: de 1440 a ancho de móvil. La navegación y las tablas no se rompen en estrecho.
- Los tests del backend (`mvn test`) pasan y no se tocan rutas ni nombres de campos de formulario por razones de aspecto.

## Revisión final

Mira la página y responde. Un "no" se arregla antes de enseñarla.

- [ ] ¿Cada botón está donde dice `mapa-web.md`, y el mapa está al día?
- [ ] ¿Se parece a la app al verla al lado? ¿Mismos colores, letra, esquinas y nombres?
- [ ] ¿Se sabe en un segundo cuál es el dato o la acción importante?
- [ ] ¿Cada caja con borde o fondo hace falta, o bastaba con espacio?
- [ ] ¿Cada color significa algo? ¿El azul solo está en lo que se toca o está elegido, y nunca en títulos ni números?
- [ ] ¿Cada tarjeta es una cosa entera, sin borde y sin otra tarjeta dentro?
- [ ] ¿Está hecho cargando, vacío, error y sin conexión?
- [ ] ¿Se ve bien en claro, en oscuro, a 1440, a 1024 y en ancho de móvil?
- [ ] ¿Va fluida en el portátil (sin efectos pesados)? ¿Respeta "reducir movimiento"?
- [ ] ¿Un efecto o animación nuevo tiene motivo, o es adorno?
