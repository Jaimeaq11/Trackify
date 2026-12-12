# Verificación del correo al registrarse

## Intención
Que nadie pueda darse de alta con un correo inventado o con el correo real de otra persona.
Solo afecta al registro con correo y contraseña (Google ya llega con `email_verified`).

## Enfoques considerados
1. **No entra hasta verificar** (elegido): una cuenta sin verificar no puede iniciar sesión ni en web ni en app.
2. Entra con funciones limitadas: descartado, en Trackify no hay nada "sensible" que capar y obliga a avisos por todas partes.
3. Entra del todo y solo se recuerda: descartado, no resuelve el problema.

Verificación por **enlace** en el correo (elegido) en vez de código de 6 cifras: reutiliza el patrón de
recuperar contraseña y no necesita pantallas nuevas de introducir código.

## Diseño
- `Usuario.verificado` (columna `boolean not null default true`): las cuentas existentes, Google y el admin
  quedan verificadas; solo el registro con correo la pone a `false`.
- `TokenVerificacion`: hash SHA-256 del token, caduca a las 24 h, un solo uso. Máximo 3 envíos por hora.
- Registro (web y API): crea la cuenta sin verificar, manda el correo y **no** inicia sesión.
  Si el correo ya existe pero sin verificar, se sustituye esa cuenta (nadie "ocupa" un correo ajeno).
- `GET /verificar?token=` → marca la cuenta y lleva a `/login?verificada`.
- Login sin verificar: Spring lo trata como cuenta bloqueada temporalmente (`accountLocked`), distinto del
  bloqueo del admin (`disabled`). Web → `/login?sinVerificar` con formulario de reenviar. API → 403 con mensaje.
- Reenviar: `POST /reenviar-verificacion` (web) y `POST /api/auth/reenviar-verificacion` (API); respuesta
  siempre igual, para no revelar qué correos existen.
- Si el envío del correo falla, la cuenta se guarda igual (se puede reenviar).
- Android: tras registrarse, diálogo "revisa tu correo" y vuelta al login; en el login, el 403 de cuenta sin
  verificar muestra aviso con acción "Reenviar".
- Admin: se ve si cada usuario está verificado.

## Fuera de alcance
Borrar automáticamente cuentas sin verificar pasados X días; verificar al cambiar de correo (no se puede cambiar).
