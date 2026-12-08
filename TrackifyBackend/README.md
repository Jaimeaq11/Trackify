# Trackify – Backend y web

Servidor Spring Boot de Trackify. Hace dos cosas:

1. **API REST para la app Android** (`/api/**`): login/registro con JWT, login con Google, rutas y perfil.
2. **Web** (resto de URLs): landing, inicio de sesión (correo o Google), registro, panel, historial de rutas,
   detalle de ruta con mapa interactivo y gráficas, mapa con todas las rutas y perfil editable.

## Stack

- Java 21, Spring Boot 4 (Web MVC, Security, OAuth2 Client, Data JPA), PostgreSQL en Supabase.
- Vistas con **Thymeleaf** y **CSS propio** (`static/css/trackify.css`), sin paso de compilación.
- Mapas con **Leaflet + OpenStreetMap** y gráficas con **Chart.js** (se cargan por CDN).

## Arrancar en local

Las credenciales van en variables de entorno (nunca en `application.properties`). Con un archivo `.env`
en esta carpeta basta con ejecutar `arrancar-servidor.bat`. Variables necesarias:

| Variable | Para qué |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Conexión a Supabase |
| `JWT_SECRET` | Firma de los tokens de la app móvil |
| `CLIENT_ID`, `CLIENT_SECRET` | Login con Google |
| `REMEMBER_ME_KEY` | Cookie "Mantener la sesión iniciada" |
| `CONTRASENIA_ADMIN` | Usuario admin que se crea al arrancar |

Después abre <http://localhost:8080>.

> Si Supabase lleva 7 días sin uso se pausa: pulsa *Restore* en su panel antes de arrancar.

## Estructura

```text
src/main/java/com/jaime/trackifybackend/
├── config/          Seguridad (dos cadenas: API con JWT y web con sesión), filtro JWT, login con Google
├── controllers/     API REST para Android (AuthRestController, RutaController, UserRestController)
│   └── web/         Controladores de la web (PublicoController, RutasController, PerfilController)
├── DTO/  models/  repositories/  services/
└── web/Formato.java Formato de números, fechas y franjas de tumbada para las vistas

src/main/resources/
├── templates/       landing, auth/ (login, registro), app/ (panel, rutas, ruta, mapa, perfil...), fragments/
└── static/          css/trackify.css, js/ (mapa, gráfica, foto de perfil...), img/logo.svg
```

Las fotos de perfil subidas desde la web se guardan en la carpeta local `uploads/`.
