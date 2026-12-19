# Bloque 1: arreglos rápidos de la app — diseño

Aprobado por Jaime (19/12/2026). Rama `feature/arreglos-app`, desde `master`.

**Para qué:** que la app parezca una aplicación de Play Store y no un prototipo, y que se entienda sin explicarla. La app manda; la web solo se toca donde comparte el mismo problema.

## Qué cambia

- **Icono de origen (2 y 3):** chip para el dispositivo y móvil para el móvil, en el historial de la app y en los listados de la web. La moto queda solo para hablar de motos. En Telemetría, icono de chip en la tarjeta del dispositivo y los textos "Se mide con…" sin emojis.
- **Datos de la moto (5):** en el detalle, ficha con una línea por dato (Marca y modelo, Año, Cilindrada, Potencia, Color); los que falten no salen. En la lista, marca y modelo en una línea y "2019, 600 cc" debajo.
- **Pantalla encendida (7):** "No apagar la pantalla durante la ruta" / "Para ver el medidor en marcha. Gasta más batería. Si se apaga, la ruta se sigue grabando."
- **Descripción (8):** sustituye a "Notas" al guardar y editar la ruta, y en la web (detalle y admin). Las notas internas de los dispositivos en el admin se quedan.
- **Títulos de sección (9):** un solo estilo para toda la app: letra de los titulares, color de texto principal y sin mayúsculas ("Métricas", "Fotos", "Descripción"…). Las etiquetas pequeñas de cada dato no cambian.
- **Fotos (10):** se eligen varias de una vez, hasta las que falten para 5. Se suben en orden con "Subiendo 2 de 4"; si alguna falla, las demás siguen y se ofrece reintentar solo las que faltan.
- **Diálogos (11):** en el de guardar, "Guardar" relleno, "Seguir grabando" normal y "Descartar" en rojo. En toda la app, rojo para lo que hace perder algo (faltaba en descartar ruta, cambios del perfil y cambios de la moto).
- **Bluetooth repetido (14):** chip para el dispositivo; el símbolo de Bluetooth solo en los botones de conectar y vincular.
- **Botones en modo claro:** los botones secundarios verdes llevan borde verde oscuro y un fondo algo más intenso. En oscuro no cambian.
- **Orden del historial (fallo):** las rutas del mismo día, por hora de inicio, la más reciente primero.
- **Ruta recuperada sin moto (fallo):** la serie del dispositivo se guarda en disco con la ruta, así no depende de estar conectado al guardarla.

## Fuera

- Elegir el móvil con el dispositivo conectado (descartado por Jaime).
- Estadísticas, miniaturas y filtros (bloque 3), paradas (bloque 2), recorte de foto (bloque 4) y el resto de la web (bloque 5).

## Formas de hacerlo

- **Estilos comunes (elegida):** un estilo para los títulos, otro para los botones secundarios y una función para los diálogos con acción en rojo. Se cambia en un sitio y todas las pantallas quedan iguales.
- **Retocar pantalla a pantalla:** descartada; es como se llegó a que unas tengan el rojo y otras no.
- **Botón verde oscuro relleno en modo claro:** descartada; competiría con el botón azul principal.

## Cómo se comprueba

Tests del backend (orden del historial) y de la app (serie guardada con la ruta, datos de la moto); después, en el Xiaomi, las pantallas tocadas en claro y en oscuro.

## Decidido para los siguientes bloques

- **Paradas (2):** tras 2 min sin pasar de 10 km/h, un punto cada 60 s; vuelve sola al ritmo normal. Se avisa en Telemetría y en la notificación de que no hay que cerrar la app ni apagar la ubicación (ni el Bluetooth con el dispositivo). El dispositivo puede quedarse sin corriente al quitar el contacto: cuenta como parada y se reconecta solo.
- **Duración:** la principal es el tiempo en marcha; el total, en pequeño.
- **Web (5):** Ajustes sin opción de reducir animaciones.
