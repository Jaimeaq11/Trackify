/* Utilidades de mapa compartidas por el detalle de ruta y el mapa general (Leaflet + OpenStreetMap) */
window.TrackifyMapa = (function () {
    "use strict";

    const COLORES = { baja: "#4ADE80", media: "#FACC15", alta: "#FB923C", extrema: "#F87171" };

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

    /** Mapa oscuro (el filtro de color está en el CSS) centrado en España mientras carga. */
    /**
     * embebido = true: el mapa va dentro de una página con scroll, así que la rueda del ratón
     * solo hace zoom después de hacer clic en el mapa (y deja de hacerlo al salir de él).
     */
    function crearMapa(elemento, embebido) {
        const mapa = L.map(elemento, { zoomControl: true, attributionControl: true, scrollWheelZoom: !embebido })
            .setView([40.0, -3.7], 6);
        if (embebido) {
            mapa.on("click", () => mapa.scrollWheelZoom.enable());
            mapa.on("mouseout", () => mapa.scrollWheelZoom.disable());
        }
        mapa.zoomControl.setPosition("bottomright");
        L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
            maxZoom: 19,
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        }).addTo(mapa);
        return mapa;
    }

    /** Punto de inicio (verde) o fin (blanco) de una trazada. */
    function marca(latlng, color) {
        return L.circleMarker(latlng, {
            radius: 7, color: "#0B1120", weight: 3, fillColor: color, fillOpacity: 1, interactive: false
        });
    }

    /** Muestra un mensaje encima del mapa (o lo oculta si mensaje es null). */
    function estado(elemento, mensaje, reintentar) {
        if (!elemento) return;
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

    function cargando(elemento, mensaje) {
        if (!elemento) return;
        elemento.classList.remove("oculto");
        elemento.innerHTML = '<div><div class="spinner"></div></div>';
        elemento.firstChild.appendChild(document.createTextNode(mensaje));
    }

    return { franja, colorTumbada, crearMapa, marca, estado, cargando, COLORES };
})();
