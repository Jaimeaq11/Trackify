# Hevy frente a nuestra comunidad

Mirado el 31/12/2026 en el Xiaomi (Hevy 3.6.2, cuenta gratuita), comparado con la rama `feature/comunidad`.
**Son propuestas: no hay nada programado.** La estructura de pestañas y el orden de trabajo están ya en `2026-12-31-red-social-design.md`, que manda sobre esto.

No visto: guardar un entrenamiento, el perfil de alguien privado, los rankings por dentro ni la versión de pago. Las guías de su web
no se pudieron leer.

## Cómo está montada Hevy

- **Tres pestañas: Inicio, Entrenar y Perfil.** Inicio es el feed. Tus datos, tu calendario y tus entrenamientos están en Perfil.
- **Todo gira alrededor de la tarjeta del entrenamiento.** Es la misma en el feed, en tu perfil, en el de otro y en el del gimnasio.
- **Publica sola:** la visibilidad por defecto es "todos" y se puede cambiar en cada entrenamiento al guardarlo.

## Comparación

| | Hevy | Trackify ahora |
|---|---|---|
| **Feed** | De quien sigues, más sugerencias de gente en medio | De quien sigues |
| **Descubrir** | Otro feed, con gente que no sigues y botón "Seguir" en la tarjeta | No hay |
| **Me gusta** | Número y "Le gusta a X y otros", a la vista de todos | Número; quiénes, solo lo ve el autor |
| **Comentarios** | Con respuestas, menciones, me gusta y emojis rápidos; los dos últimos se leen en la tarjeta | No hay |
| **Avisos** | Campana en la app y notificaciones, que se apagan por tipo | Un punto cuando hay solicitudes |
| **Buscar gente** | Buscador, sugerencias, contactos del móvil e invitar | Buscador e invitar |
| **Perfil de otro** | Tira de fotos, cifras, enlace a Instagram, gráfica por semanas, sus rutinas y entrenamientos | Cifras, descripción, país y rutas |
| **Hacer lo de otro** | "Guardar como rutina" y "Copiar entrenamiento" | No hay |
| **Sitio** | Perfil del gimnasio: quién va, sus entrenamientos y rankings | No hay |
| **Comparar** | Tú contra un amigo: entrenamientos, horas, kilos y ejercicios | No hay, a propósito |
| **Logros** | "Entrenamiento 200" y trofeos en la tarjeta; racha de semanas | Récords en Datos, solo para ti |
| **Compartir fuera** | 8 tarjetas, fondo a elegir, Stories, enlace del entrenamiento y del perfil | Una imagen (con o sin fondo) y GPX |
| **Resúmenes** | Del mes y del año, para compartir | Datos, sin nada que compartir |
| **Publicar** | Automático | A mano, viendo antes cómo queda |
| **Privacidad** | Pública o privada; cada entrenamiento, para todos o solo para ti | Privada por defecto, casa oculta, sin velocidad ni duración |
| **Seguridad** | Denunciar y bloquear | Igual, más normas y moderación en el admin |

**En lo básico estamos igual** (seguir, solicitudes, cuenta privada, perfil, buscar, bloquear y denunciar) y en privacidad vamos por delante.
**Nos falta lo que hace volver:** conversación, avisos y gente nueva.

## Qué copiaría, por orden

### Primero: que haya vida

| Cambio | En Trackify | Tamaño | TFG | App real |
|---|---|---|---|---|
| **Comentarios** | En la ruta publicada, y los dos últimos en la tarjeta. Sin respuestas ni menciones al principio. Hay que poder borrarlos y denunciarlos | Mediano | Sí | Imprescindible |
| **Campana** | Lista dentro de la app: te siguen, te aceptan, me gusta y comentarios. Las solicitudes pasan aquí | Mediano | Sí | Imprescindible |
| **Descubrir** | Selector en el título de Comunidad: "Siguiendo" o "Descubrir", solo con cuentas públicas y "Seguir" en la tarjeta | Pequeño | Sí: sin él, quien entra ve el feed vacío | Imprescindible |
| **Publicar al guardar** | "Publicar en la comunidad" en Guardar ruta; al subirse, se abre la vista previa. El aviso de ahora desaparece solo y es fácil perderlo | Pequeño | Sí | Sí |

### Después: que sea de motos

| Cambio | En Trackify | Tamaño | TFG | App real |
|---|---|---|---|---|
| **Garaje en el perfil** | Las motos con su foto, donde Hevy pone las rutinas. La matrícula puede salir en la foto: hay que avisar | Pequeño | Sí | Sí |
| **Tira de fotos en el perfil** | Las de sus rutas publicadas, arriba | Pequeño | Opcional | Sí |
| **"Ruta 50"** | Etiqueta en la tarjeta, contando solo las publicadas | Pequeño | Opcional | Sí |
| **Guardar la ruta de otro** | "Guardar para hacerla": lista de rutas pendientes y verla en el mapa al grabar, ya recortada y sin sus datos | Grande | Solo si sobra tiempo | La que más nos distinguiría |
| **Con quién ibas** | Etiquetar a otros, que tienen que aceptarlo. En Hevy lo escriben a mano en el título | Mediano | No | Sí: en moto se sale en grupo |

### Más adelante

- **Notificaciones en el móvil:** necesitan un servicio externo (Firebase). Antes, la campana.
- **Resumen del año o del mes** para compartir. Los datos ya los tenemos.
- **Más tarjetas para compartir** y enlace a tu perfil.
- **Página de una carretera o un puerto**, con las rutas que pasan por allí. Es su perfil de gimnasio, pero sin ranking.
- **Sugerencias de gente:** con pocos usuarios no hay a quién sugerir.

## Qué no copiaría

- **Rankings y "tú contra un amigo".** En el gimnasio motivan; en moto animan a correr más o a tumbar más. Ya estaban descartados.
- **Trofeo por récord de inclinación o de velocidad en la tarjeta.** Por lo mismo. El de la ruta más larga sí podría salir.
- **Racha de semanas.** Empuja a salir con mal tiempo o cansado.
- **Cuenta pública por defecto.** Un entrenamiento no dice dónde vives; una ruta, sí. Publicar cada ruta por defecto sí se copia (decidido por Jaime el 31/12/2026).
- **Hora exacta, "hace una hora" y duración.** Avisan de que no estás en casa o dejan calcular la velocidad.
- **Subir los contactos del móvil.** Mucho dato personal para lo que aporta.
- **Meter Datos y Rutas dentro de Perfil.** Lo propio quedaría escondido. Sí se copia que la app se abra en el feed y que el perfil lleve las cifras arriba.

## Una decisión que cambia el resultado

**"Descubrir" solo enseña cuentas públicas y las nuestras nacen privadas**, así que puede salir vacío. Mantendría la privada por defecto, pero
haría elegir "Privada" o "Pública" al entrar en la comunidad, explicando qué ve cada uno. Ahora el cambio está escondido en Ajustes.

## Orden propuesto

1. Fusionar la comunidad como está (PR #19), sin sacar versión de la app.
2. Cambiar la estructura, con publicar al guardar (`2026-12-31-red-social-design.md`), probarla con dos o tres amigos y sacar la versión.
3. Comentarios, campana, Descubrir y elegir pública o privada al entrar.
4. Con lo que digan los amigos, decidir qué entra del segundo bloque.
