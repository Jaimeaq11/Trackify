# Recorte de la foto de perfil (bloque 4)

**Problema:** con la librería de recorte había que mover y estirar el círculo sobre la foto, y "Usar foto" salía en gris, como desactivado.

**Diseño (aprobado el 19/12/2026):** como en WhatsApp, el círculo está fijo y se mueve la foto.

- Un dedo mueve la foto, dos dedos o doble toque la amplían, y un botón la gira 90°. La foto siempre llena el círculo.
- "Cancelar" y "Usar foto" (botón relleno) abajo. Fondo negro en los dos temas, como el visor de fotos.
- La foto se elige con el selector de Android. Si no se puede abrir, avisa y se queda la que había.
- Igual en Editar perfil y en la bienvenida. El servidor no cambia.

**Alternativa descartada:** retocar la librería `android-image-cropper`: arreglaba el botón, pero no está pensada para dejar el círculo quieto. Se quita.

**Fuera:** la foto de la moto (no se recorta) y la web (recorta sola por el centro; se verá en el bloque 5).
