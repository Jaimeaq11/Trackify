/* Detalle de ruta: trazada coloreada por tumbada + gráfica de inclinación/velocidad sincronizada con el mapa */
(function () {
    "use strict";

    const M = window.TrackifyMapa;
    const elMapa = document.getElementById("mapa");
    const elEstado = document.getElementById("mapa-estado");
    const tarjeta = document.getElementById("mapa-tarjeta");
    const lectura = document.getElementById("lectura");
    
    const mapa = M.crearMapa(elMapa, true);
    let limites = null;
    let cursor = null;

    // Índices: p = [lat, lon, velocidad, inclinación, "hh:mm:ss"]
    const LAT = 0, LON = 1, VEL = 2, INC = 3, HORA = 4;

    function cargar() {
        M.cargando(elEstado, "Cargando trazada…");
        fetch(elMapa.dataset.trazada, { headers: { Accept: "application/json" } })
            .then((r) => { if (!r.ok) throw new Error(r.status); return r.json(); })
            .then((puntos) => {
                document.getElementById("num-puntos").textContent = puntos.length.toLocaleString("es-ES");
                if (puntos.length === 0) {
                    M.estado(elEstado, "Esta ruta no tiene datos GPS");
                    sinGrafica("No hay telemetría guardada para esta ruta.");
                    return;
                }
                M.estado(elEstado, null);
                pintarTrazada(puntos);
                pintarGrafica(puntos);
            })
            .catch(() => M.estado(elEstado, "No se pudo cargar el mapa. Revisa tu conexión.", cargar));
    }

    /**
     * Cada tramo entre dos puntos toma el color de la tumbada máxima de sus extremos;
     * los tramos seguidos del mismo color se juntan en una sola línea (como en la app).
     */
    function pintarTrazada(puntos) {
        const latlngs = puntos.map((p) => [p[LAT], p[LON]]);

        // Borde del color del fondo debajo para que la trazada destaque sobre el mapa
        L.polyline(latlngs, { color: M.css("--fondo"), weight: 9, opacity: 1, interactive: false }).addTo(mapa);

        let tramo = [latlngs[0]];
        let colorActual = null;
        for (let i = 1; i < puntos.length; i++) {
            const color = M.colorTumbada(Math.max(Math.abs(puntos[i - 1][INC]), Math.abs(puntos[i][INC])));
            if (colorActual && color !== colorActual) {
                linea(tramo, colorActual);
                tramo = [latlngs[i - 1]];
            }
            colorActual = color;
            tramo.push(latlngs[i]);
        }
        if (colorActual) linea(tramo, colorActual);

        M.marca(latlngs[0], false).addTo(mapa);
        if (latlngs.length > 1) M.marca(latlngs[latlngs.length - 1], true).addTo(mapa);

        cursor = L.circleMarker(latlngs[0], {
            radius: 9, color: M.css("--fondo"), weight: 3, fillColor: M.css("--azul"), opacity: 0, fillOpacity: 0, interactive: false
        }).addTo(mapa);

        limites = L.latLngBounds(latlngs);
        encuadrar(false);
    }

    function linea(latlngs, color) {
        L.polyline(latlngs, { color, weight: 5, opacity: 1, lineCap: "round", lineJoin: "round", interactive: false }).addTo(mapa);
    }

    function encuadrar(animar) {
        if (!limites) return;
        if (limites.getNorthEast().equals(limites.getSouthWest())) mapa.setView(limites.getCenter(), 16, { animate: animar });
        else mapa.fitBounds(limites, { padding: [40, 40], animate: animar });
    }

    function moverCursor(p) {
        if (!cursor) return;
        cursor.setLatLng([p[LAT], p[LON]]);
        cursor.setStyle({ opacity: 1, fillOpacity: 1 });
    }

    function ocultarCursor() {
        if (cursor) cursor.setStyle({ opacity: 0, fillOpacity: 0 });
    }

    // ---------- Gráfica ----------
    // Unas 40 barras, cada una con el máximo de su tramo. Inclinación: derecha arriba e izquierda abajo
    // (las rutas antiguas no guardan el lado y salen solo hacia arriba). Velocidad en negro.

    const BARRAS = 40;
    let grafica = null, modo = "inclinacion", tramos = [];

    function agrupar(puntos) {
        const n = Math.min(BARRAS, puntos.length);
        const salida = [];
        for (let i = 0; i < n; i++) {
            const desde = Math.floor(i * puntos.length / n), hasta = Math.floor((i + 1) * puntos.length / n);
            let mejorInc = puntos[desde], mejorVel = puntos[desde];
            for (let j = desde; j < Math.max(hasta, desde + 1); j++) {
                if (Math.abs(puntos[j][INC]) > Math.abs(mejorInc[INC])) mejorInc = puntos[j];
                if (puntos[j][VEL] > mejorVel[VEL]) mejorVel = puntos[j];
            }
            salida.push({ inc: mejorInc, vel: mejorVel });
        }
        return salida;
    }

    function valores() {
        return tramos.map((t) => (modo === "inclinacion" ? t.inc[INC] : t.vel[VEL]));
    }

    function colores(activa) {
        const base = M.css("--texto");
        return tramos.map((t, i) => {
            const c = modo === "inclinacion" ? M.colorTumbada(t.inc[INC]) : base;
            return activa == null || activa === i ? c : atenuar(c);
        });
    }

    function atenuar(color) {
        return "color-mix(in srgb, " + color + " 28%, transparent)";
    }

    function pintarGrafica(todos) {
        if (typeof Chart === "undefined") { sinGrafica("No se pudo cargar la gráfica."); return; }
        tramos = agrupar(todos);
        const css = getComputedStyle(document.documentElement);
        Chart.defaults.font.family = css.getPropertyValue("--fuente");
        Chart.defaults.color = css.getPropertyValue("--texto-2").trim();

        grafica = new Chart(document.getElementById("grafica"), {
            type: "bar",
            data: {
                labels: tramos.map((t) => (t.inc[HORA] ? t.inc[HORA].substring(0, 5) : "")),
                datasets: [{ data: valores(), backgroundColor: colores(null), borderRadius: 4, borderSkipped: false, categoryPercentage: 1, barPercentage: .72 }]
            },
            options: {
                responsive: true, maintainAspectRatio: false, animation: false,
                interaction: { mode: "index", intersect: false },
                plugins: { legend: { display: false }, tooltip: { enabled: false } },
                scales: {
                    x: { grid: { display: false }, border: { display: false },
                         ticks: { maxRotation: 0, autoSkip: false, callback: (v, i) => (i === 0 || i === Math.floor(tramos.length / 2) || i === tramos.length - 1 ? tramos[i].inc[HORA].substring(0, 5) : "") } },
                    y: { grid: { display: false }, border: { display: false }, ticks: { display: false },
                         grace: "5%", beginAtZero: true }
                },
                onHover: (evento, elementos) => {
                    if (!elementos.length) return;
                    const i = elementos[0].index;
                    const t = tramos[i];
                    const p = modo === "inclinacion" ? t.inc : t.vel;
                    moverCursor(p);
                    mostrarLectura(p);
                    grafica.data.datasets[0].backgroundColor = colores(i);
                    grafica.update("none");
                }
            },
            plugins: [{
                // Línea de cero (inclinación a cada lado)
                id: "cero",
                afterDraw(chart) {
                    const y = chart.scales.y.getPixelForValue(0), { ctx, chartArea } = chart;
                    ctx.save(); ctx.strokeStyle = css.getPropertyValue("--linea").trim(); ctx.lineWidth = 1;
                    ctx.beginPath(); ctx.moveTo(chartArea.left, y); ctx.lineTo(chartArea.right, y); ctx.stroke(); ctx.restore();
                }
            }]
        });

        grafica.canvas.addEventListener("mouseleave", () => {
            ocultarCursor();
            grafica.data.datasets[0].backgroundColor = colores(null);
            grafica.update("none");
            lectura.innerHTML = "<span>Pasa el ratón por la gráfica</span>";
        });

        document.querySelectorAll("[data-grafica]").forEach((b) => b.addEventListener("click", () => {
            modo = b.dataset.grafica;
            document.querySelectorAll("[data-grafica]").forEach((o) => o.classList.toggle("activa", o === b));
            grafica.data.datasets[0].data = valores();
            grafica.data.datasets[0].backgroundColor = colores(null);
            grafica.update("none");
        }));
    }

    function mostrarLectura(p) {
        const fmt = (v, d) => v.toLocaleString("es-ES", { minimumFractionDigits: d, maximumFractionDigits: d });
        lectura.innerHTML = "";
        const partes = [];
        if (p[HORA]) partes.push(["", p[HORA].substring(0, 8)]);
        partes.push(["Incl. ", fmt(Math.abs(p[INC]), 1) + "°"]);
        partes.push(["Vel. ", fmt(p[VEL], 0) + " km/h"]);
        partes.forEach(([etq, val]) => {
            const span = document.createElement("span");
            span.textContent = etq;
            const fuerte = document.createElement("strong");
            fuerte.textContent = val;
            span.appendChild(fuerte);
            lectura.appendChild(span);
        });
    }

    function sinGrafica(mensaje) {
        const caja = document.querySelector(".grafica-caja");
        caja.innerHTML = "";
        const div = document.createElement("div");
        div.className = "vacio";
        div.textContent = mensaje;
        caja.appendChild(div);
        lectura.innerHTML = "";
    }

    // ---------- Controles ----------

    document.getElementById("btn-centrar").addEventListener("click", () => encuadrar(true));

    document.getElementById("btn-ampliar").addEventListener("click", () => {
        if (document.fullscreenElement) document.exitFullscreen();
        else if (tarjeta.requestFullscreen) tarjeta.requestFullscreen();
        else tarjeta.classList.toggle("pantalla-completa");
    });
    document.addEventListener("fullscreenchange", () => {
        // A pantalla completa no hay scroll de página: la rueda vuelve a hacer zoom
        if (document.fullscreenElement) mapa.scrollWheelZoom.enable(); else mapa.scrollWheelZoom.disable();
        setTimeout(() => { mapa.invalidateSize(); encuadrar(false); }, 100);
    });
    document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && tarjeta.classList.contains("pantalla-completa")) {
            tarjeta.classList.remove("pantalla-completa");
            mapa.invalidateSize();
        }
    });

    cargar();
})();
