/*
 * Cuentas del detalle de ruta: kilómetros, curvas y dónde va la ficha del mapa. Las mismas que en la app
 * (Tramos.kt, Curvas.kt y FichaMapa.kt): si cambian allí, cambian aquí. Sin nada de la página ni del mapa.
 */
globalThis.TrackifyRecorrido = (function () {
    "use strict";

    // Índices de cada punto: [lat, lon, velocidad, inclinación (sin signo), "hh:mm:ss", "IZQUIERDA" | "DERECHA" | null, corte]
    const LAT = 0, LON = 1, VEL = 2, INC = 3, LADO = 5, CORTE = 6;
    /** Por debajo se está parado: lo que baila el GPS no son kilómetros. */
    const VELOCIDAD_MIN_KMH = 3;

    function kmEntre(a, b) {
        const rad = Math.PI / 180;
        const h = Math.sin((b[LAT] - a[LAT]) * rad / 2) ** 2 +
                  Math.cos(a[LAT] * rad) * Math.cos(b[LAT] * rad) * Math.sin((b[LON] - a[LON]) * rad / 2) ** 2;
        return 2 * 6371 * Math.asin(Math.sqrt(h));
    }

    /** Cada punto con su distancia a la salida, que no suma parado ni donde no hubo GPS (corte). */
    function recorridoDe(puntos) {
        let km = 0;
        return puntos.map((p, i) => {
            const corte = i > 0 && !!p[CORTE];
            if (i > 0 && !corte) {
                const a = puntos[i - 1];
                if (a[VEL] >= VELOCIDAD_MIN_KMH || p[VEL] >= VELOCIDAD_MIN_KMH) km += kmEntre(a, p);
            }
            return { i, km, corte, p };
        });
    }

    /** Con menos de 15° no se cuenta como curva, y no se acaba hasta bajar de 8°: si no, una que baila contaría varias veces. */
    const GRADOS_CURVA = 15, GRADOS_FIN = 8;

    /** Las curvas, en orden: { izquierda, puntos, maximo }. Las rutas que no guardan el lado no tienen ninguna. */
    function curvasDe(recorrido) {
        const curvas = [];
        let abierta = [];
        const cerrar = () => {
            if (abierta.some((t) => t.p[INC] >= GRADOS_CURVA)) {
                curvas.push({
                    izquierda: abierta[0].p[LADO] === "IZQUIERDA", puntos: abierta,
                    maximo: abierta.reduce((m, t) => t.p[INC] > m.p[INC] ? t : m)
                });
            }
            abierta = [];
        };
        recorrido.forEach((t) => {
            const lado = t.p[LADO];
            if (t.corte || (abierta.length && abierta[0].p[LADO] !== lado)) cerrar();
            if (!lado || t.p[INC] < GRADOS_FIN) cerrar(); else abierta.push(t);
        });
        cerrar();
        return curvas;
    }

    // ---------- La ficha del mapa. Todo en píxeles; una caja es { x0, y0, x1, y1 } ----------

    /**
     * El punto de la trazada que hay en (x, y), o -1 si queda a más de radio. Se mide a la línea y no solo a los puntos.
     * Si la ruta pasa dos veces por ahí, gana el más cercano al anterior: al deslizar no salta de la ida a la vuelta.
     */
    function puntoEn(px, x, y, radio, anterior) {
        const cerca = [];
        let menor = radio;
        for (let i = 0; i < px.length; i++) {
            const b = px[i], a = i === 0 || b.corte ? b : px[i - 1];
            const dx = b.x - a.x, dy = b.y - a.y, largo = dx * dx + dy * dy;
            const parte = largo === 0 ? 1 : Math.min(1, Math.max(0, ((x - a.x) * dx + (y - a.y) * dy) / largo));
            const d = Math.hypot(x - a.x - parte * dx, y - a.y - parte * dy);
            if (d > radio) continue;
            cerca.push([d, parte < 0.5 ? i - 1 : i]);
            if (d < menor) menor = d;
        }
        if (!cerca.length) return -1;
        if (anterior < 0) return cerca.find(([d]) => d <= menor)[1];
        return cerca.filter(([d]) => d <= menor + 6)
            .reduce((m, c) => Math.abs(c[1] - anterior) < Math.abs(m[1] - anterior) ? c : m)[1];
    }

    const DISTANCIAS = [24, 48, 80, 120, 160];
    /** Qué parte de la ficha queda antes del punto: centrada, un poco corrida o del todo en diagonal. */
    const CORRIDAS = [0.5, 0.25, 0.75, 0, 1, -0.4, 1.4];
    const AIRE = 8;

    /**
     * Dónde va la ficha, contando desde su punto (x, y): el hueco más cercano sin trazada o, si no hay, el que menos tape.
     * Dentro de zona y sin pisar ocupado. actual se queda si vale y está cerca, para que no baile. null si no cabe.
     */
    function sitioParaFicha(x, y, ancho, alto, zona, ocupado, px, actual) {
        const opciones = actual && actual.d <= DISTANCIAS[1] ? [actual] : [];
        DISTANCIAS.forEach((d) => CORRIDAS.forEach((c) => opciones.push(
            { d, dx: d, dy: -alto * c }, { d, dx: -d - ancho, dy: -alto * c },
            { d, dx: -ancho * c, dy: d }, { d, dx: -ancho * c, dy: -d - alto })));
        // Solo cuenta la trazada a la que la ficha puede llegar
        const lejos = DISTANCIAS[DISTANCIAS.length - 1] + 1.4 * Math.max(ancho, alto) + AIRE;
        const tramos = [];
        for (let i = 1; i < px.length; i++) {
            const a = px[i - 1], b = px[i];
            if (b.corte || Math.min(a.x, b.x) > x + lejos || Math.max(a.x, b.x) < x - lejos
                || Math.min(a.y, b.y) > y + lejos || Math.max(a.y, b.y) < y - lejos) continue;
            tramos.push([a, b]);
        }
        let mejor = null, menos = Infinity;
        for (const o of opciones) {
            const c = { x0: x + o.dx, y0: y + o.dy, x1: x + o.dx + ancho, y1: y + o.dy + alto };
            if (c.x0 < zona.x0 || c.y0 < zona.y0 || c.x1 > zona.x1 || c.y1 > zona.y1) continue;
            if (ocupado.some((q) => c.x0 < q.x1 && q.x0 < c.x1 && c.y0 < q.y1 && q.y0 < c.y1)) continue;
            const tapado = trazadaDentro({ x0: c.x0 - AIRE, y0: c.y0 - AIRE, x1: c.x1 + AIRE, y1: c.y1 + AIRE }, tramos);
            if (tapado === 0) return o;
            if (tapado < menos) { menos = tapado; mejor = o; }
        }
        return mejor;
    }

    /** Cuánta trazada, en píxeles, cae dentro de la caja. */
    function trazadaDentro(caja, tramos) {
        let total = 0;
        for (const [a, b] of tramos) {
            const h = tramoEntre(a.x, b.x, caja.x0, caja.x1), v = tramoEntre(a.y, b.y, caja.y0, caja.y1);
            if (!h || !v) continue;
            const parte = Math.min(h[1], v[1]) - Math.max(h[0], v[0]);
            if (parte > 0) total += parte * Math.hypot(b.x - a.x, b.y - a.y);
        }
        return total;
    }

    /** De qué parte a qué parte (0 a 1) del camino de a a b se está entre min y max; null si nunca. */
    function tramoEntre(a, b, min, max) {
        if (a === b) return a >= min && a <= max ? [0, 1] : null;
        const uno = (min - a) / (b - a), otro = (max - a) / (b - a);
        const desde = Math.max(0, Math.min(uno, otro)), hasta = Math.min(1, Math.max(uno, otro));
        return desde < hasta ? [desde, hasta] : null;
    }

    /** El punto donde se hizo un récord ("velocidad", "izquierda" o "derecha"); null si no se midió. Igual que en la app (Tramos.kt). */
    function puntoMaximo(todos, cual) {
        const valor = cual === "velocidad" ? (t) => t.p[VEL]
            : cual === "izquierda" || cual === "derecha" ? (t) => t.p[LADO] === cual.toUpperCase() ? t.p[INC] : 0 : () => 0;
        let mejor = null;
        for (const t of todos) if (valor(t) > (mejor ? valor(mejor) : 0)) mejor = t;
        return mejor;
    }

    return { recorridoDe, curvasDe, puntoEn, sitioParaFicha, trazadaDentro, puntoMaximo };
})();
