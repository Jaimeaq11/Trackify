/* Mapa general: todas las rutas del piloto a la vez, con lista lateral para centrarlas */
(function () {
    "use strict";

    const M = window.TrackifyMapa;
    const elMapa = document.getElementById("mapa");
    const elEstado = document.getElementById("mapa-estado");
    const lista = document.getElementById("lista-mapa");
    const resumen = document.getElementById("resumen-mapa");

    const mapa = M.crearMapa(elMapa);
    const capas = new Map(); // id → { linea, limites, boton }
    let todas = null;
    let seleccionada = null;

    const fmt = (v, d) => v.toLocaleString("es-ES", { minimumFractionDigits: d, maximumFractionDigits: d });

    function fechaCorta(iso) {
        if (!iso) return "Sin fecha";
        const [a, m, d] = iso.split("-").map(Number);
        return new Date(a, m - 1, d).toLocaleDateString("es-ES", { day: "numeric", month: "short", year: "numeric" }).replace(".", "");
    }

    function cargar() {
        M.cargando(elEstado, "Cargando mapa…");
        fetch(elMapa.dataset.trazadas, { headers: { Accept: "application/json" } })
            .then((r) => { if (!r.ok) throw new Error(r.status); return r.json(); })
            .then(pintar)
            .catch(() => {
                resumen.textContent = "No se pudieron cargar las rutas.";
                M.estado(elEstado, "No se pudo cargar el mapa. Revisa tu conexión.", cargar);
            });
    }

    function pintar(rutas) {
        lista.innerHTML = "";
        const conGps = rutas.filter((r) => r.puntos.length > 0);

        if (rutas.length === 0) {
            resumen.textContent = "Todavía no tienes rutas.";
            M.estado(elEstado, "Cuando grabes rutas con la app, las verás todas aquí.");
            return;
        }
        resumen.textContent = rutas.length + (rutas.length === 1 ? " ruta" : " rutas") +
            " · " + fmt(rutas.reduce((s, r) => s + r.distanciaKm, 0), 1) + " km en total";

        rutas.forEach((ruta) => {
            const color = M.colorTumbada(ruta.inclinacionMaxima);
            const boton = crearBoton(ruta, color);
            lista.appendChild(boton);
            if (ruta.puntos.length === 0) return;

            const linea = L.polyline(ruta.puntos, { color, weight: 4, opacity: 0.85, lineCap: "round", lineJoin: "round" })
                .addTo(mapa)
                .bindPopup(popup(ruta));
            linea.on("mouseover", () => linea.setStyle({ weight: 7, opacity: 1 }));
            linea.on("mouseout", () => { if (seleccionada !== ruta.id) linea.setStyle({ weight: 4, opacity: 0.85 }); });
            linea.on("click", () => seleccionar(ruta.id, false));
            capas.set(ruta.id, { linea, limites: linea.getBounds(), boton });
        });

        if (conGps.length === 0) {
            M.estado(elEstado, "Tus rutas aún no tienen datos GPS.");
            return;
        }
        M.estado(elEstado, null);
        todas = L.latLngBounds(conGps.flatMap((r) => r.puntos));
        verTodas(false);
    }

    function crearBoton(ruta, color) {
        const boton = document.createElement("button");
        boton.type = "button";
        const barra = document.createElement("span");
        barra.className = "color";
        barra.style.background = color;
        const texto = document.createElement("span");
        const nombre = document.createElement("div");
        nombre.className = "nombre";
        nombre.textContent = ruta.nombre;
        const meta = document.createElement("div");
        meta.className = "meta";
        meta.textContent = fechaCorta(ruta.fecha) + " · " + fmt(ruta.distanciaKm, 1) + " km · " + fmt(ruta.inclinacionMaxima, 1) + "°";
        texto.append(nombre, meta);
        if (ruta.puntos.length === 0) {
            const aviso = document.createElement("div");
            aviso.className = "sin-gps";
            aviso.textContent = "Sin datos GPS";
            texto.appendChild(aviso);
        }
        boton.append(barra, texto);
        boton.addEventListener("click", () => {
            if (ruta.puntos.length === 0) window.location.href = elMapa.dataset.detalle + ruta.id;
            else seleccionar(ruta.id, true);
        });
        return boton;
    }

    function popup(ruta) {
        const div = document.createElement("div");
        const titulo = document.createElement("strong");
        titulo.textContent = ruta.nombre;
        const meta = document.createElement("div");
        meta.className = "suave";
        meta.textContent = fechaCorta(ruta.fecha) + " · " + fmt(ruta.distanciaKm, 1) + " km · " + fmt(ruta.inclinacionMaxima, 1) + "° máx.";
        const enlace = document.createElement("a");
        enlace.className = "enlace";
        enlace.href = elMapa.dataset.detalle + ruta.id;
        enlace.textContent = "Ver ruta →";
        div.append(titulo, meta, enlace);
        return div;
    }

    function seleccionar(id, centrar) {
        capas.forEach((c, otroId) => {
            const activa = otroId === id;
            c.boton.classList.toggle("activa", activa);
            c.linea.setStyle(activa ? { weight: 7, opacity: 1 } : { weight: 4, opacity: 0.45 });
            if (activa) c.linea.bringToFront();
        });
        seleccionada = id;
        const capa = capas.get(id);
        if (centrar && capa) {
            mapa.fitBounds(capa.limites, { padding: [50, 50] });
            capa.linea.openPopup(capa.limites.getCenter());
        }
    }

    function verTodas(animar) {
        seleccionada = null;
        capas.forEach((c) => { c.boton.classList.remove("activa"); c.linea.setStyle({ weight: 4, opacity: 0.85 }); });
        mapa.closePopup();
        if (todas) mapa.fitBounds(todas, { padding: [40, 40], animate: animar });
    }

    document.getElementById("btn-centrar").addEventListener("click", () => verTodas(true));
    cargar();
})();
