/* Mapa general: las rutas del periodo elegido (nunca todas a la vez), con lista lateral para centrarlas */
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

    /** Un 0 exacto es que no se midió, como Formato.maxima. */
    const maxima = (grados) => grados > 0 ? fmt(grados, 1) + "°" : "—";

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

    // Nunca se pintan todas a la vez (sería una maraña de líneas): se elige un periodo y solo salen las de esas fechas.
    // Por defecto, el último día con rutas.
    const selPeriodo = document.getElementById("mapa-periodo");
    const rango = document.getElementById("mapa-rango");
    const desde = document.getElementById("mapa-desde");
    const hasta = document.getElementById("mapa-hasta");
    let rutas = [];

    const iso = (f) => f.getFullYear() + "-" + String(f.getMonth() + 1).padStart(2, "0") + "-" + String(f.getDate()).padStart(2, "0");
    // Las mismas fechas que los filtros de Rutas (trackify.js) y de la app
    function haceDias(n) { const f = new Date(); f.setDate(f.getDate() - (n - 1)); return iso(f); } // hoy cuenta como uno
    function haceMeses(n) {
        const f = new Date(), dia = f.getDate();
        f.setMonth(f.getMonth() - n);
        if (f.getDate() !== dia) f.setDate(0); // ese mes no tiene ese día: el último que tenga
        return iso(f);
    }

    /** [desde, hasta] del periodo elegido, en "aaaa-mm-dd"; null en un extremo = sin límite. */
    function periodo() {
        const v = selPeriodo.value;
        if (v === "dia") {
            const dias = rutas.map((r) => r.fecha).filter(Boolean).sort();
            const ultimo = dias.length ? dias[dias.length - 1] : null;
            return [ultimo, ultimo];
        }
        if (v === "dias-7") return [haceDias(7), null];
        if (v === "dias-30") return [haceDias(30), null];
        if (v === "meses-3") return [haceMeses(3), null];
        if (v === "meses-12") return [haceMeses(12), null];
        return [desde.value || null, hasta.value || null];
    }

    function pintar(todasLasRutas) {
        rutas = todasLasRutas;
        if (rutas.length === 0) {
            resumen.textContent = "Todavía no tienes rutas.";
            document.querySelector(".mapa-filtro").classList.add("oculto");
            M.estado(elEstado, "Cuando grabes rutas con la app, las verás aquí.");
            return;
        }
        aplicar();
    }

    function aplicar() {
        // Se limpia lo anterior
        capas.forEach((c) => c.linea.remove());
        capas.clear();
        lista.innerHTML = "";
        todas = null;
        seleccionada = null;
        mapa.closePopup();

        const [d0, d1] = periodo();
        const visibles = rutas.filter((r) => r.fecha && (!d0 || r.fecha >= d0) && (!d1 || r.fecha <= d1));
        const conGps = visibles.filter((r) => r.tramos.length > 0);

        if (visibles.length === 0) {
            resumen.textContent = "Ninguna ruta en esas fechas.";
            M.estado(elEstado, "No hay rutas en ese periodo. Prueba con otras fechas.");
            return;
        }
        resumen.textContent = visibles.length + (visibles.length === 1 ? " ruta" : " rutas") +
            " · " + fmt(visibles.reduce((s, r) => s + r.distanciaKm, 0), 1) + " km en este periodo";

        visibles.forEach((ruta) => {
            const color = M.colorTumbada(ruta.inclinacionMaxima);
            const boton = crearBoton(ruta, color);
            lista.appendChild(boton);
            if (ruta.tramos.length === 0) return;

            // Varios tramos: donde no hubo GPS la línea se corta
            const linea = L.polyline(ruta.tramos, { color, weight: 4, opacity: 0.85, lineCap: "round", lineJoin: "round" })
                .addTo(mapa)
                .bindPopup(popup(ruta));
            linea.on("mouseover", () => linea.setStyle({ weight: 7, opacity: 1 }));
            linea.on("mouseout", () => { if (seleccionada !== ruta.id) linea.setStyle({ weight: 4, opacity: 0.85 }); });
            linea.on("click", () => seleccionar(ruta.id, false));
            capas.set(ruta.id, { linea, limites: linea.getBounds(), boton });
        });

        if (conGps.length === 0) {
            M.estado(elEstado, "Las rutas de ese periodo no tienen datos GPS.");
            return;
        }
        M.estado(elEstado, null);
        todas = L.latLngBounds(conGps.flatMap((r) => r.tramos.flat()));
        verTodas(false);
    }

    selPeriodo.addEventListener("change", () => {
        rango.classList.toggle("oculto", selPeriodo.value !== "elegir");
        aplicar();
    });
    desde.addEventListener("change", aplicar);
    hasta.addEventListener("change", aplicar);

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
        meta.textContent = fechaCorta(ruta.fecha) + " · " + fmt(ruta.distanciaKm, 1) + " km · " + maxima(ruta.inclinacionMaxima);
        texto.append(nombre, meta);
        if (ruta.tramos.length === 0) {
            const aviso = document.createElement("div");
            aviso.className = "sin-gps";
            aviso.textContent = "Sin datos GPS";
            texto.appendChild(aviso);
        }
        boton.append(barra, texto);
        boton.addEventListener("click", () => {
            if (ruta.tramos.length === 0) window.location.href = elMapa.dataset.detalle + ruta.id;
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
        meta.textContent = fechaCorta(ruta.fecha) + " · " + fmt(ruta.distanciaKm, 1) + " km · " + maxima(ruta.inclinacionMaxima) + " máx.";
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
