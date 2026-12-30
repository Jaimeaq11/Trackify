/*
 * Mientras el servidor tarda en mandar la página siguiente, enseña su silueta (huecos con brillo) en vez de dejar
 * la anterior quieta. Si llega antes de ESPERA, no sale nada. Las clases son las de las páginas de verdad.
 */
(function () {
    "use strict";

    const ESPERA = 250;

    // Las fotos que aún no han llegado
    document.querySelectorAll(".galeria img, .moto-foto img, .foto-lado img").forEach((img) => {
        if (img.complete) return;
        const marco = img.closest("figure, .moto-foto, .foto-lado");
        const quitar = () => marco.classList.remove("brillo");
        marco.classList.add("brillo");
        img.addEventListener("load", quitar, { once: true });
        img.addEventListener("error", quitar, { once: true });
    });

    const hueco = (ancho, alto, esquina) =>
        `<span class="hueco" style="--ancho:${ancho}; --alto:${alto}px; --esquina:${esquina || 6}px"></span>`;
    const varios = (n, trozo) => trozo.repeat(n);
    const titulo = '<div class="cabecera-pagina"><div class="columna-huecos">' + hueco("240px", 36, 10) + hueco("180px", 16) + "</div></div>";
    const dato = '<div class="columna-huecos">' + hueco("50%", 12) + hueco("70%", 24) + "</div>";
    const recorrido = '<section class="tarjeta recorrido">' + hueco("110px", 20) + '<div class="km">' + hueco("210px", 60, 12) + "</div>" +
        varios(3, '<div class="rec-fila">' + hueco("70px", 17) + dato + dato + "</div>") + "</section>";
    const lado = "<div>" + hueco("170px", 170, 16) + hueco("90px", 34, 8) + hueco("70px", 14) + "</div>";
    const inclinacion = '<section class="tarjeta">' + hueco("170px", 20) + '<div class="lados-moto">' + lado + lado + "</div></section>";
    const rutas = (n) => '<ul class="lista-rutas">' + varios(n, '<li class="item-ruta"><div>' + hueco("78px", 78, 14) +
        '<div class="columna-huecos">' + hueco("45%", 17) + hueco("30%", 13) + "</div></div></li>") + "</ul>";
    const pagina = (dentro) => '<div class="principal"><div class="contenedor">' + dentro + "</div></div>";

    const siluetas = [
        [/^\/panel$/, () => pagina(titulo + '<div class="dos-tarjetas">' + recorrido + inclinacion + "</div>")],
        [/^\/rutas$/, () => pagina(titulo + rutas(6))],
        [/^\/rutas\/\d+$/, () => pagina(titulo + '<div class="dos-tarjetas mapa-y-datos"><section class="tarjeta mapa-tarjeta brillo"></section>' +
            '<div class="columna">' + recorrido + inclinacion + "</div></div>")],
        [/^\/motos$/, () => pagina(titulo + '<div class="motos-rejilla">' + varios(3, '<div class="tarjeta moto-tarjeta"><div class="moto-foto brillo"></div>' +
            '<div class="moto-info columna-huecos">' + hueco("50%", 19) + hueco("70%", 14) + "</div></div>") + "</div>")],
        [/^\/motos\/\d+$/, () => pagina(titulo + '<div class="dos-tarjetas">' + recorrido + inclinacion + "</div>")],
        [/^\/perfil$/, () => pagina('<section class="tarjeta"><div class="perfil-cabecera">' + hueco("96px", 96, 48) +
            '<div class="columna-huecos">' + hueco("220px", 30, 8) + hueco("180px", 16) + "</div></div></section>" +
            '<div class="tarjeta">' + varios(3, '<div class="rec-fila">' + hueco("90px", 17) + dato + dato + "</div>") + "</div>")],
        [/^\/mapa$/, () => '<div class="mapa-general"><aside class="lateral"><div class="lateral-cabecera columna-huecos">' + hueco("180px", 26, 8) +
            hueco("120px", 14) + hueco("100%", 48, 16) + '</div></aside><div class="zona-mapa"><div class="mapa-estado brillo"></div></div></div>']
    ];

    const principal = document.querySelector("main");
    if (!principal || !document.querySelector(".cabecera-app")) return; // solo dentro, no en la landing ni en el login
    const menu = [...document.querySelectorAll(".nav-app a")];
    const activo = menu.find((a) => a.classList.contains("activo"));
    let espera = null, puesta = null;

    const marcar = (enlace) => menu.forEach((a) => a.classList.toggle("activo", a === enlace));

    function quitar() {
        clearTimeout(espera);
        if (!puesta) return;
        puesta.remove();
        puesta = null;
        principal.classList.remove("oculto");
        marcar(activo);
    }

    function poner(silueta, destino) {
        quitar();
        puesta = document.createElement("div");
        puesta.className = "esqueleto";
        puesta.setAttribute("role", "status");
        puesta.innerHTML = '<span class="sr-only">Cargando…</span>' + silueta();
        principal.classList.add("oculto");
        principal.after(puesta);
        marcar(menu.find((a) => destino === a.pathname || destino.startsWith(a.pathname + "/")));
        window.scrollTo(0, 0);
    }

    document.addEventListener("click", (e) => {
        const enlace = e.target.closest("a[href]");
        if (!enlace || e.defaultPrevented || e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
        if (enlace.target || enlace.hasAttribute("download") || enlace.origin !== location.origin) return;
        if (enlace.hash && enlace.pathname === location.pathname) return;
        const silueta = siluetas.find(([ruta]) => ruta.test(enlace.pathname));
        if (!silueta) return;
        clearTimeout(espera);
        espera = setTimeout(() => poner(silueta[1], enlace.pathname), ESPERA);
    });
    // Al volver atrás el navegador enseña la página como se quedó; con Escape se cancela la carga
    window.addEventListener("pageshow", quitar);
    document.addEventListener("keydown", (e) => { if (e.key === "Escape") quitar(); });
})();
