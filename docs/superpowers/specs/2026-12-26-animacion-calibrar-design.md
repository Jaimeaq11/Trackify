# Animación de la pantalla de calibrar

**Para qué:** que se entienda sin leer cómo hay que poner la moto en cada paso. Si se inclina al lado contrario, el
dispositivo mide mal y la app no puede saberlo.

**Decidido con Jaime (26/12/2026):**
- Un piloto en su moto **visto desde atrás**: de frente, la derecha del piloto queda a la izquierda de la pantalla.
- Paso 1: recta y quieta, con la vertical de referencia.
- Paso 2: sale recta, se inclina a la derecha hasta 22°, se queda y vuelve, en bucle (4 s). Franja azul de 15° a 30°.
- Mientras el dispositivo mide: quieta e inclinada.
- Va en el hueco entre las instrucciones y el botón. Es una guía, no enseña la inclinación real.

**Opciones:** dibujarla en la app con `Canvas` (elegida: no pesa, usa los colores del tema y se prueba el movimiento) o un
vídeo o Lottie (más peso, otra librería y no cambia solo entre claro y oscuro).

**Detalles:** con las animaciones de Android quitadas se ve inclinada y quieta; en segundo plano se para; el dibujo va
apoyado abajo para que un aviso no lo mueva.
