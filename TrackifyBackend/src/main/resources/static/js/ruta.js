/* Detalle de ruta: trazada coloreada por tumbada + gráfica de inclinación/velocidad sincronizada con el mapa */
(function () {
    "use strict";

    const M = window.TrackifyMapa;
    const elMapa = document.getElementById("mapa");
    const elEstado = document.getElementById("mapa-estado");
    const tarjeta = document.getElementById("mapa-tarjeta");
    const lectura = document.getElementById("lectura");
    const MAX_PUNTOS_GRAFICA = 1500;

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

        // Sombra debajo para que la línea destaque sobre el mapa
        L.polyline(latlngs, { color: "#020617", weight: 9, opacity: 0.55, interactive: false }).addTo(mapa);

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

        M.marca(latlngs[0], "#34D399").addTo(mapa);
        if (latlngs.length > 1) M.marca(latlngs[latlngs.length - 1], "#F1F5F9").addTo(mapa);

        cursor = L.circleMarker(latlngs[0], {
            radius: 8, color: "#F1F5F9", weight: 3, fillColor: "#38BDF8", opacity: 0, fillOpacity: 0, interactive: false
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

    function pintarGrafica(todos) {
        if (typeof Chart === "undefined") { sinGrafica("No se pudo cargar la gráfica."); return; }

        // Si hay muchísimos puntos, se muestra uno de cada N (el mapa sí los usa todos)
        const paso = Math.max(1, Math.ceil(todos.length / MAX_PUNTOS_GRAFICA));
        const puntos = todos.filter((_, i) => i % paso === 0);

        const etiquetas = puntos.map((p, i) => (p[HORA] ? p[HORA].substring(0, 8) : String(i + 1)));
        const css = getComputedStyle(document.documentElement);
        const rejilla = "rgba(148, 163, 184, .08)";
        const texto = css.getPropertyValue("--texto-tenue").trim() || "#64748B";

        Chart.defaults.font.family = css.getPropertyValue("--fuente");
        Chart.defaults.color = texto;

        const grafica = new Chart(document.getElementById("grafica"), {
            type: "line",
            data: {
                labels: etiquetas,
                datasets: [
                    {
                        label: "Inclinación (°)", yAxisID: "inc",
                        data: puntos.map((p) => Math.abs(p[INC])),
                        borderColor: "#38BDF8", backgroundColor: "rgba(56, 189, 248, .12)",
                        fill: true, borderWidth: 2, pointRadius: 0, tension: 0.25
                    },
                    {
                        label: "Velocidad (km/h)", yAxisID: "vel",
                        data: puntos.map((p) => p[VEL]),
                        borderColor: "#34D399", borderWidth: 1.5, pointRadius: 0, tension: 0.25, borderDash: [4, 3]
                    }
                ]
            },
            options: {
                responsive: true, maintainAspectRatio: false, animation: false,
                interaction: { mode: "index", intersect: false },
                plugins: {
                    legend: { position: "bottom", labels: { boxWidth: 12, boxHeight: 2, padding: 16 } },
                    tooltip: { enabled: false }
                },
                scales: {
                    x: { grid: { color: rejilla }, ticks: { maxTicksLimit: 8, maxRotation: 0 } },
                    inc: { position: "left", beginAtZero: true, grid: { color: rejilla },
                           title: { display: true, text: "Inclinación (°)" } },
                    vel: { position: "right", beginAtZero: true, grid: { drawOnChartArea: false },
                           title: { display: true, text: "km/h" } }
                },
                onHover: (evento, elementos) => {
                    if (!elementos.length) return;
                    const p = puntos[elementos[0].index];
                    moverCursor(p);
                    mostrarLectura(p);
                }
            },
            plugins: [{
                // Línea vertical en la posición del ratón
                id: "guia",
                afterDraw(chart) {
                    const activo = chart.getActiveElements()[0];
                    if (!activo) return;
                    const { ctx, chartArea } = chart;
                    ctx.save();
                    ctx.strokeStyle = "rgba(241, 245, 249, .35)";
                    ctx.lineWidth = 1;
                    ctx.beginPath();
                    ctx.moveTo(activo.element.x, chartArea.top);
                    ctx.lineTo(activo.element.x, chartArea.bottom);
                    ctx.stroke();
                    ctx.restore();
                }
            }]
        });

        grafica.canvas.addEventListener("mouseleave", () => {
            ocultarCursor();
            lectura.innerHTML = "<span>Pasa el ratón por la gráfica</span>";
        });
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
