# Distribución: dónde va cada cosa

Se decide por lo que está haciendo el motero, no por el hueco que quede libre.

## 1. Las situaciones

| Situación | Cómo está | Qué necesita | Consecuencia |
|---|---|---|---|
| Antes de salir | De pie, con prisa, quizá con guantes | Empezar | Un botón grande abajo; lo demás, ya elegido de la última vez |
| En marcha | Mira un instante y no toca | Inclinación y velocidad | Dos datos enormes, sin navegación ni decisiones |
| En una parada | Baja de la moto, guarda el móvil | Saber que no se pierde nada | Estado "en pausa" claro; sigue sola, sin pedirle nada |
| Al terminar | Cansado, quiere irse | Guardar sin pensar | Nombre ya puesto, lo demás opcional |
| En casa | Sentado, con tiempo | Revivir la ruta | Mapa, datos, curvas y fotos, con detalle |
| Ver a otros | Sentado, a ratos | Por dónde han ido los demás | Inicio, la primera pestaña: rutas de otros, sin velocidad ni rankings |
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
9. ¿Es ver o encontrar a otros moteros? → **Inicio**. Quién ve una ruta mía se decide al guardarla o en Editar ruta.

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
| Tiempo total, con las paradas | Si ha habido alguna | | Si hubo alguna | | |
| Máxima de inclinación | Cada lado | | Cada lado | Récord de cada lado | Récord de cada lado |
| Velocidad máxima | | | Sí | Récord | Récord |
| Velocidad media | | | Sí | | |
| Curvas, fotos, descripción | | Una foto | Sí | | |
| Número de rutas y evolución de km | | | | Sí | Número |
| Con qué se grabó | | Icono | | | |
| Moto | | Si hay más de una | Sí | | |

Los datos van por temas, uno por fila (Tiempo, Velocidad, Rutas), con los kilómetros en grande encima. Si hubo paradas, junto
a "En marcha" sale "Total"; si no, solo "En marcha", porque son iguales. **El tiempo parado no se enseña** (quitado por Jaime el
30/12/2026; la web lo mantiene). Nunca "35 min / 1 h": parece un progreso. Grabando, el total va en pequeño bajo el tiempo: se
mira de un vistazo. La velocidad media, los récords y el orden usan el tiempo en marcha.

La excepción es la notificación: solo cabe un cronómetro y es siempre el total, para que no salte al empezar o acabar una
parada. En la parada, el tiempo en marcha va en el texto.

Perfil no lleva estadísticas: ya tienen su pestaña. Sus cifras (rutas publicadas, seguidores y seguidos) son de la comunidad, sin kilómetros. Si un dato parece encajar en dos sitios, va completo en uno y, como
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
- Cinco pestañas fijas: **Inicio, Rutas, Grabar, Datos, Perfil**, con Grabar destacada en el centro. La app se abre en Inicio, o en Grabar si
  hay una ruta en marcha o sin guardar. Al minimizar la ruta se vuelve a la última pestaña. Android recomienda de 3 a 5 y del mismo nivel: Ajustes y
  Mis motos no son pestañas.
- La barra desaparece en la pantalla de grabar en marcha, en los detalles y en los formularios. Grabando se puede
  minimizar: vuelven las pestañas y encima sale la pestañita de la ruta.
- Detalle: flecha atrás arriba a la izquierda. Formulario: ✕ a la izquierda y "Guardar" como botón principal abajo.
- Salir de un formulario con cambios pregunta antes.

**Ventanas**
- Filtros y elecciones cortas: hoja inferior. Confirmaciones: diálogo. Más de dos campos: pantalla completa.
- Esperas que bloquean y pueden alargarse (conectar, buscar ubicación, guardar la ruta): pop up (`DialogoEspera`) con qué está
  haciendo y, si falla, por qué. Las cortas se ven en su sitio (el botón o la barra de carga): un pop up sería un parpadeo.
- **Cargar datos de una pantalla: su silueta** (`Esqueleto`, `esqueleto_*.xml`), con los huecos donde irá cada dato y un brillo de
  izquierda a derecha. Sale solo si tarda más de 0,25 s y nunca encima de datos que ya se ven. Nada de pantallas a medias con
  ceros o motos rectas.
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
Pestañita encima de la barra, solo en las cinco pestañas: flecha para volver a la izquierda, estado, tiempo y km en
medio, papelera a la derecha. Lo que rompería la ruta (cerrar sesión, eliminar la cuenta o tocar la moto que graba) avisa
de que hay una ruta sin terminar.

### Guardar ruta
Lo importante es el nombre: es lo único que hay que decidir, y no hay más campos a la vista.
1. "Seguir grabando", arriba a la izquierda.
2. El nombre haciendo de título, ya propuesto, con su etiqueta, una línea azul debajo y un lápiz. Al tocarlo se selecciona entero.
3. Mapa con la trazada y tres datos: distancia, en marcha y total (sin paradas, la inclinación máxima).
4. Tarjeta con una fila por cosa opcional: moto (solo si hay varias; sale la última usada), "Añadir descripción" y "Añadir
   fotos". El campo solo está mientras se escribe: al cerrar el teclado, la fila enseña el texto y se toca para cambiarlo.
5. Solo en la comunidad, fila "Visibilidad", con lo elegido escrito: "Todos" (o "Seguidores", si la cuenta es privada) o "Solo yo". Abre una
   hoja con las dos opciones y "Enseñar la inclinación", que con "Solo yo" desaparece. Viene puesto lo de Ajustes › Comunidad: se publica
   sin preguntar, pero siempre a la vista. Con fotos, avisa de que no se vea la casa ni la matrícula.
6. Abajo: "Guardar ruta" y, debajo, "Descartar ruta" en rojo.

Al terminar se va a Inicio si la ruta se publica y a Rutas si no. Sin conexión, lo elegido se queda con la ruta y se publica al subirse.

### Rutas
1. Buscador y un botón de filtros con el número de filtros puestos (hoja inferior: fechas, moto, grabada con, orden).
2. Una tarjeta por ruta, la más reciente primero, **todas del mismo alto** tengan fotos o no. A la izquierda, el minimapa: la
   trazada coloreada sobre un cuadrado liso. En medio, nombre (en una línea, cortado si no cabe), fecha y distancia y tiempo.
   Delante de la fecha, en gris, el icono de con qué se grabó (móvil o chip); detrás, la moto, solo si hay rutas de más de una. En la
   comunidad, un candado marca las que solo ve su dueño: se marca lo privado, no lo publicado.
   A la derecha, si hay fotos, una pequeña con un contador de las demás. La inclinación no sale en la lista.
3. Tocar en cualquier parte abre el detalle.

Caben unas cinco por pantalla. Elegido por Jaime frente al mapa a lo ancho.

### Detalle de ruta
1. Mapa a sangre con la trazada coloreada; flecha atrás y ⋯ encima. Tocar el mapa lo amplía. Al bajar se va con lo demás.
2. Nombre, fecha y moto.
3. Tarjeta "Recorrido": kilómetros en grande, fila de tiempo y fila de velocidad (media y máxima).
4. Tarjeta "Inclinación máxima": una moto por lado, inclinada justo los grados que pone debajo. Sin medir, recta, gris y "—".
5. Tarjeta "Curvas": cuántas hay, las tres más inclinadas y el botón de la lista. 6. Fotos. 7. Descripción, si la hay.

No hay gráfica en la app (quitada por Jaime el 30/12/2026 hasta que se eche en falta); en la web sigue.

### Mapa ampliado
1. La ruta entera, sin nada encima. Llevaba los grados de las curvas y se quitaron (Jaime, 30/12/2026): mareaban y tapaban el mapa.
2. Al tocar un punto, una ficha cerca, sin tapar la ruta, con la velocidad, la inclinación con su lado y el kilómetro. Hasta entonces, abajo, "Toca
   cualquier punto de la ruta".
3. Abajo, la leyenda de colores y el botón de volver a centrar.

### Datos
Dos apartados, con un selector **Resumen / Récords** arriba del todo y debajo el periodo (Todo, Año, Mes). **Cada apartado recuerda su propio periodo** y los dos empiezan en Todo.
Maquetas "Datos B" del lienzo del 22/12/2026.

**Resumen**
1. Tarjeta "Recorrido": kilómetros en grande, fila de rutas (total y media) y fila de tiempo (en marcha).
2. Tarjeta "Kilómetros por mes": barras con escala; la elegida en azul y su valor escrito. Empieza en el primer mes con rutas
   (los 12 últimos como mucho). Con un mes elegido, o rutas en uno solo, van por días.

**Récords**
1. Tarjeta "Inclinación máxima", con las dos motos del detalle y el nombre de su ruta en azul, que se toca para abrirla.
2. Tarjeta "Otros récords": una fila para cada uno (velocidad máxima, ruta más larga, más tiempo en marcha) con el valor, el
   nombre de la ruta, la fecha y una flecha.

### Perfil
1. De título, el @usuario, con candado si la cuenta es privada; sin comunidad, "Perfil". Lápiz para editar y rueda de Ajustes, siempre arriba a la derecha.
2. Foto y, a su lado, rutas publicadas, seguidores y seguidos. Debajo, nombre, país y descripción, si la hay. Sin comunidad, sin cifras.
3. Mis motos, una tarjeta por moto con su foto y si lleva dispositivo. "Añadir", junto al título.
4. Publicadas, con las mismas tarjetas de Inicio pero sin autor. Solo en la comunidad.

### Inicio
Se mira parado, para ver por dónde han ido otros; por eso es lo primero al abrir la app. Lo importante es la ruta de cada tarjeta: quién, recorrido y foto, nombre, día y moto, y
abajo km, inclinación (si la enseña) y corazón. El recorrido va liso, en azul: los colores dirían en qué curva se inclinó. **Nunca** salen la velocidad,
la duración, la hora ni las curvas, ni hay rankings. Los "me gusta" son un número pequeño; quién los da solo lo ve el autor.
Buscar y solicitudes son iconos arriba, porque se usan de vez en cuando.

Quien no ha entrado ve la invitación y, debajo, sus tres últimas rutas: Inicio nunca sale vacío ni obliga a entrar.

### Perfil de otro
La misma cabecera que Perfil, con el @usuario de título y las cifras junto a la foto, sin km ni motos; y Seguir. Debajo, sus rutas, o por qué no se ven (cuenta privada,
solicitud pendiente o ninguna publicada). Lo que ya no se puede ver "no está disponible", sin decir el motivo: así no se sabe si te han bloqueado.

### Moto
1. Foto y nombre; si tiene apodo, debajo la marca y el modelo.
2. Tarjetas "Recorrido" (rutas, en marcha y velocidad máxima) e "Inclinación máxima", como en el detalle de ruta.
3. Tarjeta del dispositivo: su nombre, estado, **calibrar** y desvincular; si no tiene, la explicación y "Vincular dispositivo"
   (sin línea de "Sin dispositivo"). Calibrar va aquí, y no en
   Ajustes, porque es de ese aparato y de esa moto. El botón está siempre activo: si no está conectado, lo conecta con el
   pop up de siempre y abre la calibración. En Calibrar, un dibujo enseña cómo poner la moto, siempre visto desde atrás
   (de frente, la derecha sale al revés) y con la misma moto que la inclinación máxima.
4. Tarjeta "Ficha": año, cilindrada, potencia y color, un dato por línea.

⋯ para editar y eliminar la moto.

### Ajustes
Una tarjeta por grupo, con el título del grupo encima en pequeño y gris, y el estado de cada cosa a la vista. Cuenta y Acerca
de, igual:
1. Apariencia: modo oscuro.
2. Grabación: mantener la pantalla encendida; permisos y batería, que avisa en rojo si Android restringe la batería. Solo se
   afirma lo que la app puede leer.
3. Cuenta y aplicación: Comunidad, Cuenta y Acerca de, cada una en su pantalla. Comunidad: cuenta pública, visibilidad de las rutas nuevas,
   sitios ocultos, personas bloqueadas y, en rojo, salir. Cuenta: correo, cambiar contraseña, cerrar sesión y, al final y en rojo,
   eliminar cuenta. Acerca de: versión, privacidad y normas de uso.

Interruptor en lo de sí o no; flecha en lo que abre otra pantalla. Las opciones se llaman en positivo ("Mantener", no "No
apagar"), con una ayuda corta y sin punto final.

### Login, registro y bienvenida
Una cosa por pantalla en la bienvenida (nombre, moto, foto, país, descripción, la comunidad y, al final, los permisos con su motivo; todo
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
