/* Utilidades de mapa compartidas por el detalle de ruta y el mapa general (Leaflet, con el fondo de MapLibre) */
window.TrackifyMapa = (function () {
    "use strict";

    /** Los colores salen del CSS, así cambian con el tema (claro u oscuro). */
    const css = (nombre) => getComputedStyle(document.documentElement).getPropertyValue(nombre).trim();
    const COLORES = {
        get baja() { return css("--r-baja"); }, get media() { return css("--r-media"); },
        get alta() { return css("--r-alta"); }, get extrema() { return css("--r-extrema"); }
    };

    /** Mismos cortes que la app Android: < 15°, 15–30°, 30–40°, > 40°. */
    function franja(grados) {
        const g = Math.abs(grados);
        if (g < 15) return "baja";
        if (g < 30) return "media";
        if (g < 40) return "alta";
        return "extrema";
    }

    function colorTumbada(grados) {
        return COLORES[franja(grados)];
    }

    // La carpeta del estilo sale de este mismo script: así vale también si la web no cuelga de la raíz
    const CARPETA_ESTILO = new URL("estilo-mapa/", document.currentScript.src);
    const sistemaOscuro = window.matchMedia("(prefers-color-scheme: dark)");

    /** El estilo del mapa que toca según el tema: el elegido en Ajustes o, si no, el del sistema. */
    function urlEstilo() {
        const tema = document.documentElement.getAttribute("data-tema");
        const oscuro = tema === "oscuro" || (tema !== "claro" && sistemaOscuro.matches);
        return new URL(oscuro ? "oscuro.json" : "claro.json", CARPETA_ESTILO).href;
    }

    /**
     * El fondo: datos de OpenFreeMap dibujados con nuestro estilo (herramientas/generar-estilo-mapa.py).
     * Si el navegador no puede (sin WebGL), se queda el fondo liso con la trazada.
     */
    function ponerFondo(mapa) {
        try {
            const fondo = L.maplibreGL({
                style: urlEstilo(),
                attributionControl: { customAttribution:
                    '<a href="https://openfreemap.org">OpenFreeMap</a> · <a href="https://www.openmaptiles.org/">© OpenMapTiles</a> · ' +
                    '<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap</a>' }
            }).addTo(mapa);
            sistemaOscuro.addEventListener("change", () => fondo.getMaplibreMap().setStyle(urlEstilo()));
        } catch (e) {
            console.warn("No se pudo dibujar el fondo del mapa", e);
        }
    }

    /**
     * Mapa centrado en España mientras carga.
     * embebido = true: el mapa va dentro de una página con scroll, así que la rueda del ratón
     * solo hace zoom después de hacer clic en el mapa (y deja de hacerlo al salir de él).
     */
    function crearMapa(elemento, embebido) {
        const mapa = L.map(elemento, { zoomControl: true, attributionControl: true, scrollWheelZoom: !embebido, maxZoom: 19,
            zoomSnap: embebido ? 0.25 : 1 }) // con saltos de 1, una ruta puede quedarse a la mitad de su tamaño
            .setView([40.0, -3.7], 6);
        if (embebido) {
            mapa.on("click", () => mapa.scrollWheelZoom.enable());
            mapa.on("mouseout", () => mapa.scrollWheelZoom.disable());
        }
        mapa.zoomControl.setPosition("bottomright");
        ponerFondo(mapa);
        return mapa;
    }

    /** Salida: círculo hueco. Llegada: círculo relleno. Con borde del color del texto. */
    function marca(latlng, llegada) {
        return L.circleMarker(latlng, {
            radius: 8, color: css("--texto"), weight: 4, fillColor: llegada ? css("--texto") : css("--fondo"),
            fillOpacity: 1, interactive: false
        });
    }

    /** Muestra un mensaje encima del mapa (o lo oculta si mensaje es null). */
    function estado(elemento, mensaje, reintentar) {
        if (!elemento) return;
        elemento.classList.remove("brillo");
        if (mensaje == null) { elemento.classList.add("oculto"); return; }
        elemento.classList.remove("oculto");
        elemento.innerHTML = "";
        const caja = document.createElement("div");
        caja.textContent = mensaje;
        if (reintentar) {
            const boton = document.createElement("button");
            boton.className = "btn btn-secundario btn-peq";
            boton.type = "button";
            boton.textContent = "Reintentar";
            boton.style.display = "flex";
            boton.style.margin = "14px auto 0";
            boton.addEventListener("click", reintentar);
            caja.appendChild(boton);
        }
        elemento.appendChild(caja);
    }

    /** El brillo de carga en el hueco del mapa; el mensaje es para quien usa lector de pantalla. */
    function cargando(elemento, mensaje) {
        if (!elemento) return;
        elemento.classList.remove("oculto");
        elemento.classList.add("brillo");
        elemento.innerHTML = '<span class="sr-only"></span>';
        elemento.firstChild.textContent = mensaje;
    }

    return { franja, colorTumbada, crearMapa, marca, estado, cargando, COLORES, css };
})();
