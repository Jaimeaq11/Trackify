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

    // Índices: p = [lat, lon, velocidad, inclinación (sin signo), "hh:mm:ss", "IZQUIERDA" | "DERECHA" | null, corte (no se une al anterior: sin GPS)]
    const LAT = 0, LON = 1, VEL = 2, INC = 3, HORA = 4, LADO = 5, CORTE = 6;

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
     * Donde no hubo GPS, la línea se corta.
     */
    function pintarTrazada(puntos) {
        const latlngs = puntos.map((p) => [p[LAT], p[LON]]);

        // Borde del color del fondo debajo para que la trazada destaque sobre el mapa
        const seguidos = [];
        puntos.forEach((p, i) => { if (i === 0 || p[CORTE]) seguidos.push([]); seguidos[seguidos.length - 1].push(latlngs[i]); });
        L.polyline(seguidos, { color: M.css("--fondo"), weight: 9, opacity: 1, interactive: false }).addTo(mapa);

        let tramo = [latlngs[0]];
        let colorActual = null;
        for (let i = 1; i < puntos.length; i++) {
            if (puntos[i][CORTE]) {
                if (colorActual) linea(tramo, colorActual);
                colorActual = null;
                tramo = [latlngs[i]];
                continue;
            }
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
    // Línea con ejes (como la de la app): kilómetros abajo; grados o km/h a la izquierda. Una cosa cada vez.
    // Inclinación: "Izquierda" arriba y "Derecha" abajo con línea de cero y los colores de inclinación: la ruta avanza
    // hacia la derecha de la pantalla, así que la izquierda del piloto queda arriba. Velocidad: línea del color del texto con relleno suave.
    // Cada punto de la línea guarda el máximo de su tramo para no perder curvas. Se amplía con dos tiradores.

    const PUNTOS_MAX = 700;
    let grafica = null, modo = "inclinacion", todos = [], serie = [], activo = -1;
    let kmTotal = 0, conLado = false, desde = 0, hasta = 1;     // ventana visible, en proporción 0..1 de la ruta
    const fmt = (v, d) => v.toLocaleString("es-ES", { minimumFractionDigits: d, maximumFractionDigits: d });

    /** Kilómetros acumulados de cada punto; los huecos sin GPS cortan la línea y no suman. */
    function conKilometros(puntos) {
        const R = 6371, rad = Math.PI / 180;
        let km = 0;
        return puntos.map((p, i) => {
            const corte = i > 0 && !!p[CORTE];
            if (i > 0 && !corte) {
                const q = puntos[i - 1];
                const a = Math.sin((p[LAT] - q[LAT]) * rad / 2) ** 2 +
                          Math.cos(q[LAT] * rad) * Math.cos(p[LAT] * rad) * Math.sin((p[LON] - q[LON]) * rad / 2) ** 2;
                km += 2 * R * Math.asin(Math.sqrt(a));
            }
            return { km, corte, p };
        });
    }

    /** La inclinación, con signo: a la derecha, negativa (hacia abajo). */
    function valorDe(t) {
        if (modo === "velocidad") return t.p[VEL];
        return t.p[LADO] === "DERECHA" ? -t.p[INC] : t.p[INC];
    }

    /** Hasta dónde llega el eje: con lados, lo mismo arriba que abajo y sin cambiar al ampliar. */
    function ajustarEjeY(eje) {
        const dosLados = modo === "inclinacion" && conLado;
        const tope = Math.max(2, Math.ceil(Math.max(...todos.map((t) => t.p[INC])) / 20)) * 20;
        eje.min = dosLados ? -tope : 0;
        eje.max = dosLados ? tope : undefined;
    }

    /** Los puntos de la ventana, repartidos en como mucho PUNTOS_MAX tramos con el máximo de cada uno. */
    function construirSerie() {
        const k0 = desde * kmTotal, k1 = hasta * kmTotal;
        const visibles = todos.filter((t) => t.km >= k0 && t.km <= k1);
        const n = Math.min(PUNTOS_MAX, visibles.length);
        serie = [];
        for (let i = 0; i < n; i++) {
            const a = Math.floor(i * visibles.length / n), b = Math.max(Math.floor((i + 1) * visibles.length / n), a + 1);
            let mejor = visibles[a], corte = false;
            for (let j = a; j < b; j++) {
                if (visibles[j].corte) corte = true;
                if (Math.abs(valorDe(visibles[j])) > Math.abs(valorDe(mejor))) mejor = visibles[j];
            }
            serie.push({ x: mejor.km, y: valorDe(mejor), t: mejor, corte });
        }
    }

    function datos() {
        // Un hueco sin GPS se deja como hueco en la línea
        const salida = [];
        serie.forEach((s, i) => {
            if (i > 0 && s.corte) salida.push({ x: s.x, y: null });
            salida.push({ x: s.x, y: s.y });
        });
        return salida;
    }

    function pintarGrafica(puntos) {
        if (typeof Chart === "undefined") { sinGrafica("No se pudo cargar la gráfica."); return; }
        todos = conKilometros(puntos);
        kmTotal = todos[todos.length - 1].km || 1;
        conLado = todos.some((t) => t.p[LADO]);
        construirSerie();

        const css = getComputedStyle(document.documentElement);
        Chart.defaults.font.family = css.getPropertyValue("--fuente");
        Chart.defaults.color = css.getPropertyValue("--texto-2").trim();
        const color = (n) => css.getPropertyValue(n).trim();

        const opciones = {
            type: "line",
            data: { datasets: [{
                data: datos(), parsing: false, normalized: true, spanGaps: false,
                borderWidth: 2.5, pointRadius: 0, pointHitRadius: 0, tension: 0, fill: false,
                borderColor: color("--texto"),
                segment: { borderColor: (c) => modo === "inclinacion"
                    ? M.colorTumbada(Math.max(Math.abs(c.p0.parsed.y), Math.abs(c.p1.parsed.y))) : color("--texto") }
            }] },
            options: {
                responsive: true, maintainAspectRatio: false, animation: false,
                interaction: { mode: "nearest", axis: "x", intersect: false },
                layout: { padding: { top: 6, right: 6 } },
                plugins: { legend: { display: false }, tooltip: { enabled: false } },
                scales: {
                    x: { type: "linear", min: desde * kmTotal, max: hasta * kmTotal, grid: { display: false }, border: { color: color("--linea") },
                         ticks: { maxTicksLimit: 7, callback: (v) => fmt(v, v < 10 ? 1 : 0) + " km" } },
                    y: { grid: { color: color("--linea") }, border: { display: false }, grace: "8%",
                         ticks: { maxTicksLimit: 5, callback: (v) => fmt(Math.abs(v), 0) + (modo === "inclinacion" ? "°" : " km/h") } }
                },
                onHover: (evento, elementos) => {
                    if (!elementos.length) return;
                    const idx = elementos[0].index;
                    const s = grafica.data.datasets[0].data[idx];
                    const real = serie.find((q) => q.x === s.x && q.y === s.y);
                    if (!real) return;
                    activo = real.x;
                    moverCursor(real.t.p);
                    mostrarLectura(real.t);
                    grafica.draw();
                }
            },
            plugins: [{
                id: "guias",
                beforeDatasetsDraw(chart) {
                    const { ctx, chartArea: a, scales: { y } } = chart;
                    ctx.save();
                    if (modo === "velocidad") {
                        // Relleno gris suave bajo la línea
                        const pts = chart.getDatasetMeta(0).data.filter((p) => !isNaN(p.y));
                        if (pts.length > 1) {
                            ctx.beginPath(); ctx.moveTo(pts[0].x, y.getPixelForValue(0));
                            pts.forEach((p) => ctx.lineTo(p.x, p.y));
                            ctx.lineTo(pts[pts.length - 1].x, y.getPixelForValue(0)); ctx.closePath();
                            ctx.fillStyle = "color-mix(in srgb, " + color("--texto") + " 10%, transparent)"; ctx.fill();
                        }
                    } else {
                        // Línea de cero y etiquetas escritas de cada lado
                        const y0 = y.getPixelForValue(0);
                        ctx.strokeStyle = color("--texto-2"); ctx.globalAlpha = .6; ctx.lineWidth = 1;
                        ctx.beginPath(); ctx.moveTo(a.left, y0); ctx.lineTo(a.right, y0); ctx.stroke();
                        ctx.globalAlpha = 1; ctx.fillStyle = color("--texto-2"); ctx.font = "600 12px " + color("--fuente");
                        ctx.textAlign = "left";
                        if (conLado) {
                            ctx.fillText("Izquierda", a.left + 8, a.top + 14);
                            ctx.fillText("Derecha", a.left + 8, a.bottom - 8);
                        }
                    }
                    ctx.restore();
                },
                afterDatasetsDraw(chart) {
                    // Línea y punto azules donde está el cursor
                    if (activo < 0) return;
                    const { ctx, chartArea: a, scales: { x, y } } = chart;
                    const s = serie.find((q) => q.x === activo);
                    if (!s || x.getPixelForValue(activo) < a.left - 1 || x.getPixelForValue(activo) > a.right + 1) return;
                    const px = x.getPixelForValue(s.x), py = y.getPixelForValue(s.y);
                    ctx.save();
                    ctx.strokeStyle = color("--azul"); ctx.lineWidth = 2;
                    ctx.beginPath(); ctx.moveTo(px, a.top); ctx.lineTo(px, a.bottom); ctx.stroke();
                    ctx.fillStyle = color("--azul"); ctx.strokeStyle = color("--suave"); ctx.lineWidth = 3;
                    ctx.beginPath(); ctx.arc(px, py, 6, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
                    ctx.restore();
                }
            }]
        };
        ajustarEjeY(opciones.options.scales.y);
        grafica = new Chart(document.getElementById("grafica"), opciones);

        grafica.canvas.addEventListener("mouseleave", () => {
            activo = -1; ocultarCursor(); grafica.draw();
            lectura.innerHTML = "<span>Pasa el ratón por la gráfica</span>";
        });

        function redibujar() {
            construirSerie();
            const eje = grafica.options.scales.x;
            eje.min = desde * kmTotal; eje.max = hasta * kmTotal;
            ajustarEjeY(grafica.options.scales.y);
            grafica.data.datasets[0].data = datos();
            grafica.update("none");
        }

        document.querySelectorAll("[data-grafica]").forEach((b) => b.addEventListener("click", () => {
            modo = b.dataset.grafica;
            document.querySelectorAll("[data-grafica]").forEach((o) => o.classList.toggle("activa", o === b));
            activo = -1; ocultarCursor();
            redibujar();
        }));

        // Dos tiradores para elegir el tramo; botón para volver a la ruta entera
        const t0 = document.getElementById("tirador-ini"), t1 = document.getElementById("tirador-fin");
        const rango = document.getElementById("rango-visible"), reset = document.getElementById("ver-entera");
        const pintarRango = () => {
            const a = +t0.value / 1000, b = +t1.value / 1000;
            rango.style.setProperty("--a", (a * 100) + "%"); rango.style.setProperty("--b", (b * 100) + "%");
            reset.classList.toggle("oculto", a === 0 && b === 1);
        };
        const mover = (quien) => () => {
            let a = +t0.value, b = +t1.value;
            if (b - a < 20) { if (quien === 0) { a = b - 20; t0.value = a; } else { b = a + 20; t1.value = b; } }
            desde = a / 1000; hasta = b / 1000;
            pintarRango(); redibujar();
        };
        t0.addEventListener("input", mover(0)); t1.addEventListener("input", mover(1));
        reset.addEventListener("click", () => { t0.value = 0; t1.value = 1000; desde = 0; hasta = 1; pintarRango(); redibujar(); });
        pintarRango();
    }

    function mostrarLectura(t) {
        const p = t.p;
        lectura.innerHTML = "";
        const grande = document.createElement("strong");
        grande.className = "valor-grande";
        grande.textContent = modo === "inclinacion" ? fmt(Math.abs(p[INC]), 1) + "°" : fmt(p[VEL], 0) + " km/h";
        lectura.appendChild(grande);
        const resto = document.createElement("span");
        resto.textContent = "km " + fmt(t.km, 1) + (p[HORA] ? " · " + p[HORA].substring(0, 8) : "");
        lectura.appendChild(resto);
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
