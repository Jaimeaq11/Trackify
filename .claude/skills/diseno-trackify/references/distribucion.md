# Distribución: dónde va cada cosa

Se decide por lo que está haciendo el motero, no por el hueco que quede libre.

## 1. Las situaciones

| Situación | Cómo está | Qué necesita | Consecuencia |
|---|---|---|---|
| Antes de salir | De pie, con prisa, quizá con guantes | Empezar | Un botón grande abajo; lo demás, ya elegido de la última vez |
| En marcha | Mira un instante y no toca | Inclinación y velocidad | Dos datos enormes, sin navegación ni decisiones |
| En una parada | Baja de la moto, guarda el móvil | Saber que no se pierde nada | Estado "en pausa" claro; sigue sola, sin pedirle nada |
| Al terminar | Cansado, quiere irse | Guardar sin pensar | Nombre ya puesto, lo demás opcional |
| En casa | Sentado, con tiempo | Revivir la ruta | Mapa, datos, gráfica y fotos, con detalle |
| Mantenimiento | De vez en cuando | Encontrarlo | Todo en Perfil y Ajustes, con nombres claros |

En marcha se diseña para **miradas de menos de 2 segundos** (límite por mirada de las guías de distracción de la
NHTSA para coches; en moto, como poco, igual de estricto). Nada que haya que leer, buscar o confirmar.

## 2. Qué va en cada sitio

El sitio de todo lo que ya existe está en [mapa.md](./mapa.md). Para algo nuevo, responde en orden y quédate con el primer
"sí"; luego, la zona dentro de la pantalla sale del apartado 3.

**Acciones y opciones**
1. ¿Se usa en cada salida? → **Grabar**.
2. ¿Se hace con una ruta concreta (editar, compartir)? → el **detalle de esa ruta**.
3. ¿Se hace con varias rutas (buscar, filtrar, borrar varias)? → **Rutas**.
4. ¿Se hace con una moto o su dispositivo? → la **pantalla de esa moto**.
5. ¿Dice quién eres (foto, nombre, país, descripción)? → **Perfil**.
6. ¿Cambia cómo se comporta la app, y se toca de vez en cuando? → **Ajustes**.
7. ¿Es de la cuenta (contraseña, cerrar sesión, eliminar)? → **Ajustes › Cuenta**.
8. ¿Es información de la app (versión, privacidad, ayuda)? → **Ajustes › Acerca de**.

En corto: **Perfil es lo que eres y lo que tienes; Ajustes es cómo quieres que funcione la app.** Si algo se toca a menudo,
no es un ajuste: va junto a lo que afecta. Y si el sistema ya lo resuelve, no se repite.

Si ninguna da un "sí", o dos sitios parecen igual de buenos, no se coloca en el hueco que quede: se mira cómo lo hace una
app real, se le propone al usuario un sitio con el motivo y, cuando lo apruebe, se añade la regla aquí y la fila al mapa.

**Datos**
1. ¿Cambia mientras conduces y sirve de un vistazo? → **En marcha**.
2. ¿Habla de una sola salida? → **Detalle de ruta**.
3. ¿Sirve para reconocer una ruta entre otras? → **lista de Rutas**, y solo eso.
4. ¿Suma o compara varias salidas? → **Datos**.
5. ¿Es lo mismo, pero de una moto? → la **pantalla de esa moto**.

| Dato | En marcha | Lista | Detalle | Datos | Moto |
|---|---|---|---|---|---|
| Inclinación y velocidad del momento | Sí | | | | |
| Distancia | Sí | Sí | Sí | Total, media por ruta y récord | Total |
| Tiempo en marcha | Sí | Sí | Sí | Total y récord | Total |
| Tiempo total, con las paradas | Si ha habido alguna | | Si hubo alguna | Suma | |
| Máxima de inclinación | Cada lado | | Cada lado | Récord de cada lado | Récord de cada lado |
| Velocidad máxima | | | Sí | Récord | Récord |
| Velocidad media | | | Sí | | |
| Gráfica de la ruta, fotos, descripción | | Una foto | Sí | | |
| Número de rutas y evolución de km | | | | Sí | Número |
| Con qué se grabó | | Icono | | | |
| Moto | | Si hay más de una | Sí | | |

Si hubo paradas, los tiempos van en una fila propia de tres datos iguales, **En marcha, Parado y Total**, encima de los demás
(detalle, guardar y Datos), y "En marcha" deja su casilla de siempre; sin paradas no sale la fila, porque son iguales. Nunca
"35 min / 1 h": parece un progreso. Grabando, en cambio, el total va en pequeño bajo el tiempo: se mira de un vistazo. La
velocidad media, los récords y el orden usan el tiempo en marcha.

La excepción es la notificación: solo cabe un cronómetro y es siempre el total, para que no salte al empezar o acabar una
parada. En la parada, el tiempo en marcha va en el texto.

Perfil no lleva estadísticas: ya tienen su pestaña. Si un dato parece encajar en dos sitios, va completo en uno y, como
mucho, resumido en el otro.

## 3. Reglas de colocación

**Acciones**
- Un solo botón principal por pantalla, a lo ancho y abajo, al alcance del pulgar. Fijo: no se va al hacer scroll.
- Editar, eliminar y compartir algo: menú ⋯ arriba a la derecha de ese algo. Como mucho un icono suelto a su lado.
- Añadir: junto a lo que se añade ("Añadir fotos" en la sección Fotos).
- Una acción sobre un dato va pegada a ese dato. Nunca un botón suelto entre dos bloques.
- Lo que no se puede usar dice por qué. Si es una opción, se deja elegir y lo explican el estado y el botón principal,
  desactivado ("Necesitas un dispositivo Trackify"), con el enlace que lo arregla.
- Lo que pierde datos pide confirmación, en rojo y con el verbo exacto ("Descartar ruta"). Con tres opciones: la
  principal rellena, la neutra sin relleno y la destructiva en rojo.
- Finalizar no borra nada: lleva a guardar, y desde ahí se puede seguir grabando.

**Contenido**
- Una máxima que no se ha medido sale como "—", nunca "0,0°".
- De arriba abajo: qué es → lo importante → el detalle → lo opcional.
- Datos del mismo rango, mismo tamaño y en la misma rejilla (2 o 3 columnas). Ninguno descolgado debajo en pequeño.
- Izquierda y derecha siempre en su lado de la pantalla, nunca al revés ni una encima de otra.
- Un dato por línea o celda; nada de frases con puntos (•) entre datos, salvo fecha y moto bajo un título.
- El mismo dato no sale dos veces en la pantalla, ni el mismo icono con dos significados.
- Una sección vacía dice qué saldrá ahí y cómo llenarla, o no sale.

**Navegación**
- Cuatro pestañas fijas: **Grabar, Rutas, Datos, Perfil**. Android recomienda de 3 a 5 y del mismo nivel: Ajustes y
  Mis motos no son pestañas.
- La barra desaparece en la pantalla de grabar en marcha, en los detalles y en los formularios. Grabando se puede
  minimizar: vuelven las pestañas y encima sale la pestañita de la ruta.
- Detalle: flecha atrás arriba a la izquierda. Formulario: ✕ a la izquierda y "Guardar" como botón principal abajo.
- Salir de un formulario con cambios pregunta antes.

**Ventanas**
- Filtros y elecciones cortas: hoja inferior. Confirmaciones: diálogo. Más de dos campos: pantalla completa.
- Esperas que bloquean y pueden alargarse (conectar, buscar ubicación, guardar la ruta): pop up (`DialogoEspera`) con qué está
  haciendo y, si falla, por qué. Las cortas se ven en su sitio (el botón o la barra de carga): un pop up sería un parpadeo.
  En marcha, ninguno.
- Sin GPS un buen rato en marcha (3 min; un túnel no llega): notificación que suena una vez, con la hora en que se perdió. No
  sale si la señal se pierde con la moto ya parada.
- Avisos de algo que ya ha pasado: snackbar. Estados que duran (grabando, sin señal): fijos en pantalla.

**Textos**
- Botones con verbo y objeto: "Guardar ruta", no "Aceptar".
- Un concepto, un nombre en toda la app: "descripción" (no "notas"), "inclinación", "en marcha", "dispositivo".
- Sin jerga: ni ESP32, ni C1/C2, ni BLE. Un ajuste se llama por lo que consigue, con una línea de ayuda.
- Unidad siempre junto al número.

## 4. Pantallas

### Grabar, antes de salir
Arriba, a sangre, el mapa con tu posición en el centro; debajo, una hoja con todo lo demás, como el detalle de ruta.
1. Estado como título, con una línea debajo: "Listo para salir", "Falta conectar", "Falta el dispositivo".
   Con el dispositivo conectado, icono de Bluetooth en azul. La búsqueda y sus fallos van en un pop up, no aquí.
   La línea de debajo solo dice lo que la app sabe: "Se graba con el GPS del móvil", no "GPS con señal" (la posición del
   mapa puede venir de la red). Con el móvil elegido y sin giróscopo: "Sin inclinación: este móvil no tiene giróscopo".
2. Mapa con tu posición (punto azul con halo), que no se mueve con el dedo. No hay medidor: antes de salir no hay nada que
   medir. Sin permiso o con la ubicación apagada, en su sitio "Activa la ubicación para verte en el mapa" y "Activar";
   mientras no se sabe nada, "Buscando tu posición…". Si solo hay una posición de hace rato, el mapa se centra pero sin
   punto. El GPS del mapa se para al salir de la pestaña, al apagar la pantalla y al empezar la ruta.
   **Con el dispositivo elegido, la posición es la suya** y la ubicación del móvil ni se usa ni se pide: "Conecta el
   dispositivo para verte en el mapa", "Esperando la señal GPS del dispositivo…" y, con señal, el punto.
3. Selector Móvil / Dispositivo, con lo último usado. Dispositivo se puede elegir aunque no haya ninguno vinculado; esa
   elección no se recuerda, para que la app siga abriendo en Móvil. Al cambiar de opción **nada se mueve**: el hueco del
   texto y del enlace está reservado y solo aparecen o desaparecen.
4. Botón: "Iniciar ruta", "Conectar dispositivo", o "Necesitas un dispositivo Trackify" desactivado, con "Vincular
   dispositivo" encima.
5. Al iniciar sin señal GPS, pop up "Buscando ubicación…": con señal la ruta empieza sola; "Empezar sin GPS" es para salir de
   un garaje. El tiempo no cuenta mientras se busca.
6. Con el ahorro de batería del móvil puesto, antes de todo eso sale "Tu ruta se puede cortar", con "Cambiar ajuste" y
   "Empezar igualmente". Si elige lo segundo no se repite: queda una línea encima del botón con "Arreglar". Lleva a donde se quita en ese móvil (en Android 11 o inferior, menos Xiaomi, la lista
   de Android, con los pasos en un aviso breve).

7. Con el dispositivo conectado y sin calibrar, una línea bajo el selector: "Dispositivo sin calibrar", con "Calibrar". No
   impide empezar, se quita al calibrar y su hueco está reservado (el mismo de "Vincular dispositivo").

No va aquí: recalibrar, motos, ajustes ni estadísticas. Iniciar ruta nunca pide añadir una moto: eso va en la bienvenida.

### Grabar, en marcha
1. Arriba: flecha para minimizar, punto rojo "Grabando" y tiempo. Con el dispositivo, su icono de Bluetooth; si se
   pierde, "Reconectando…" en gris, sin pop up. Sin señal, "Esperando señal GPS…", también en gris; con la ubicación del móvil apagada, "Activa la ubicación del móvil para grabar".
2. Centro: inclinación enorme, con arco y lado. Por debajo de 10 km/h, "Mide desde 10 km/h" en vez de un número. Sin giróscopo, "Sin inclinación".
3. Debajo: velocidad (el segundo dato más grande), distancia y máximas de cada lado.
4. Abajo: "Finalizar ruta", solo, y sin azul.

En una parada, la línea de estado pasa a "Ruta en pausa" y dice qué no hay que apagar. El mapa en directo queda
fuera por ahora (solo está antes de salir): gasta batería y compite con la inclinación.

### Grabando, minimizada
Pestañita encima de la barra, solo en las cuatro pestañas: flecha para volver a la izquierda, estado, tiempo y km en
medio, papelera a la derecha. Lo que rompería la ruta (cerrar sesión, eliminar la cuenta o tocar la moto que graba) avisa
de que hay una ruta sin terminar.

### Guardar ruta
1. Resumen: trazada, distancia, tiempo en marcha (o los tres tiempos si hubo paradas) y máxima.
2. Nombre (ya propuesto), moto (la última usada), descripción y fotos, opcionales.
3. Abajo: "Guardar ruta". Arriba a la izquierda, "Seguir grabando". "Descartar ruta", en rojo y al final.

### Rutas
1. Buscador y un botón de filtros con el número de filtros puestos (hoja inferior: fechas, moto, grabada con, orden).
2. Una tarjeta por ruta, la más reciente primero, **todas del mismo alto** tengan fotos o no. A la izquierda, el minimapa: la
   trazada coloreada sobre un cuadrado liso. En medio, nombre (en una línea, cortado si no cabe), fecha y distancia y tiempo.
   Delante de la fecha, en gris, el icono de con qué se grabó (móvil o chip); detrás, la moto, solo si hay rutas de más de una.
   A la derecha, si hay fotos, una pequeña con un contador de las demás. La inclinación no sale en la lista.
3. Tocar en cualquier parte abre el detalle.

Caben unas cinco por pantalla. Elegido por Jaime frente al mapa a lo ancho.

### Detalle de ruta
1. Mapa a sangre con la trazada coloreada; flecha atrás y ⋯ encima. Tocar el mapa lo amplía. **Al bajar, el mapa encoge**
   hasta tres cuartos de su alto y ahí se queda, para que al tocar la gráfica se vea a la vez el punto en el mapa.
2. Nombre, fecha y moto.
3. Tarjeta con seis datos en 3 × 2: distancia, en marcha, velocidad máxima / máxima izquierda, máxima derecha, media. Con
   paradas: los tres tiempos, una línea fina y distancia, velocidad máxima, media / máxima izquierda, máxima derecha.
4. Tarjeta con el selector y la gráfica de línea; al arrastrar, el punto se mueve en el mapa, y los tiradores de abajo amplían.
5. Tarjeta de curvas: cuántas a cada lado, la más inclinada (solo los grados y el lado) y el botón de la lista, que lleva lo demás. 6. Tarjeta de fotos. 7. Tarjeta de descripción, si la hay.

### Datos
Dos apartados, con un selector **Resumen / Récords** arriba del todo y debajo el periodo (Todo, Año, Mes). **Cada apartado recuerda su propio periodo** y los dos empiezan en Todo.
Maquetas "Datos B" del lienzo del 22/12/2026.

**Resumen**
1. Tarjeta de kilómetros: la cifra en grande y su gráfica de barras con escala; la barra elegida en azul y su valor escrito.
2. Tres tarjetas en fila: rutas, en marcha y media por ruta, cada una con su icono. Con paradas, antes va una tarjeta con
   los tres tiempos y en la fila quedan rutas y media.

**Récords**
1. Tarjeta de máxima inclinación: un arco con los colores de inclinación hasta el récord de cada lado, izquierda y derecha, y el
   nombre de su ruta, que se toca para abrirla.
2. Una tarjeta por récord (velocidad máxima, ruta más larga, más tiempo en marcha) con la trazada de su ruta, el valor, el nombre
   y la fecha, y una flecha.

### Perfil
1. Foto, nombre, país y descripción, si la hay. Lápiz para editar y rueda de Ajustes, arriba a la derecha.
2. Mis motos, una tarjeta por moto con su foto y si lleva dispositivo. "Añadir moto" al final de la lista.

### Moto
1. Foto, nombre y tarjeta con la ficha, un dato por línea.
2. Tarjeta con sus números: rutas, distancia, en marcha, velocidad máxima y récord de cada lado.
3. Tarjeta del dispositivo: su nombre, estado, **calibrar** y desvincular; si no tiene, la explicación y "Vincular dispositivo"
   (sin línea de "Sin dispositivo"). Calibrar va aquí, y no en
   Ajustes, porque es de ese aparato y de esa moto. El botón está siempre activo: si no está conectado, lo conecta con el
   pop up de siempre y abre la calibración. En Calibrar, un dibujo enseña cómo poner la moto, siempre visto desde atrás
   (de frente, la derecha sale al revés).

⋯ para editar y eliminar la moto.

### Ajustes
Una tarjeta por grupo, con el título del grupo encima en pequeño y gris, y el estado de cada cosa a la vista. Cuenta y Acerca
de, igual:
1. Apariencia: modo oscuro.
2. Grabación: mantener la pantalla encendida; permisos y batería, que avisa en rojo si Android restringe la batería. Solo se
   afirma lo que la app puede leer.
3. Cuenta y aplicación: Cuenta y Acerca de, cada una en su pantalla. Cuenta: correo, cambiar contraseña, cerrar sesión y, al final y en rojo,
   eliminar cuenta. Acerca de: versión y privacidad.

Interruptor en lo de sí o no; flecha en lo que abre otra pantalla. Las opciones se llaman en positivo ("Mantener", no "No
apagar"), con una ayuda corta y sin punto final.

### Login, registro y bienvenida
Una cosa por pantalla en la bienvenida (nombre, moto, foto, país, descripción y, al final, los permisos con su motivo; todo
se puede dejar para luego: lo que falte se pide al iniciar la ruta), con progreso
arriba y "Continuar" fijo abajo. En el login: logo, correo,
contraseña, botón principal y Google debajo. En horizontal, dos columnas: trazada y nombre a la izquierda, formulario a la
derecha (`layout-land/activity_login.xml`, con los mismos ids: si se cambia uno, cambiar el otro).

## 5. De dónde sale

- **Strava, grabar:** "Start" abajo, los ajustes en una hoja inferior y "Finish" lleva a la pantalla de guardar.
  <https://support.strava.com/en-us/articles/15402137-recording-an-activity>
- **Strava, detalle:** mapa, fotos y datos en una sola página, con un resumen siempre visible.
  <https://support.strava.com/en-us/articles/15401886-ride-activity-pages>
- **Calimoto:** al terminar sale el resumen y ahí se pone nombre y se guarda. Pausar está en un menú; Trackify lo hace solo.
  <https://support.calimoto.com/hc/en-us/articles/8235400613532-How-Do-I-Record-a-Ride>
- **Android, navegación:** <https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns>
- **Android, ajustes:** solo preferencias que se tocan poco; lo frecuente, junto a lo que afecta; Ajustes no es una
  pestaña; cuenta e información de la app, en pantallas aparte.
  <https://developer.android.com/design/ui/mobile/guides/patterns/settings>
- **NHTSA, distracción:** <https://www.nhtsa.gov/sites/nhtsa.gov/files/811820.pdf>
- **Uso real de Jaime:** sus quejas sobre la app (datos descolgados, iconos repetidos, "notas" y "descripción", ajustes
  que no se entienden) son las reglas de contenido y textos de arriba.

La tabla de datos y lo que no tiene fuente aquí es criterio propio. Si hay que resolver algo nuevo, mira primero cómo lo hace una app real
y añade el enlace.
