/* Hero de la landing: mapa de carreteras en perspectiva con la ruta dibujándose.
   Las carreteras (carreteras.js) se pintan una vez; cada fotograma solo se añade el último tramo de ruta
   y se mueve la cámara con transformaciones. Si el equipo va lento, en móvil o con "reducir movimiento",
   se deja el mapa quieto con la ruta ya dibujada. */
(function () {
    "use strict";
    var cr = document.getElementById("cr");
    if (!cr || typeof MAPA === "undefined") return;

    var R = MAPA.ruta, n = R.length, W = MAPA.w, H = MAPA.h, K = 0.9, KR = 1.5;
    // remuestreo cada 6 px siguiendo la ruta exacta (sin suavizar, para no salirse de la carretera):
    // así el avance va a velocidad constante
    (function () {
        var S = [R[0]], falta = 6;
        for (var i = 1; i < n; i++) {
            var a = R[i - 1], b = R[i], L = Math.hypot(b[0] - a[0], b[1] - a[1]), pos = 0;
            while (L - pos >= falta) { pos += falta; S.push([a[0] + (b[0] - a[0]) * pos / L, a[1] + (b[1] - a[1]) * pos / L]); falta = 6; }
            falta -= L - pos;
        }
        S.push(R[n - 1]); R = S; n = R.length;
    })();
    var cam = document.getElementById("cam"), plano = document.getElementById("plano");
    var elI = document.getElementById("hd-i"), elD = document.getElementById("hd-d");
    var css = function (v) { return getComputedStyle(document.documentElement).getPropertyValue(v).trim(); };
    // color continuo: verde -> amarillo -> naranja -> rojo según la inclinación (mismos tonos que la app)
    var PARADAS = [[0, 74, 222, 128], [18, 250, 204, 21], [32, 251, 146, 60], [42, 248, 113, 113]];
    var colorTumbada = function (a) {
        a = Math.min(42, Math.abs(a));
        for (var i = 1; i < PARADAS.length; i++) {
            if (a <= PARADAS[i][0]) {
                var p0 = PARADAS[i - 1], p1 = PARADAS[i], u = (a - p0[0]) / (p1[0] - p0[0]);
                return "rgb(" + Math.round(p0[1] + (p1[1] - p0[1]) * u) + "," + Math.round(p0[2] + (p1[2] - p0[2]) * u) + "," + Math.round(p0[3] + (p1[3] - p0[3]) * u) + ")";
            }
        }
        return "rgb(248,113,113)";
    };

    // ---- carreteras: un solo lienzo, una sola vez ----
    cr.width = Math.round(W * K); cr.height = Math.round(H * K);
    cr.style.width = W + "px"; cr.style.height = H + "px";
    var xr = cr.getContext("2d");
    xr.setTransform(K, 0, 0, K, 0, 0);
    xr.fillStyle = "#07080A"; xr.fillRect(0, 0, W, H);
    xr.lineJoin = xr.lineCap = "round";
    function pintar(lista, color, ancho, alfa) {
        xr.strokeStyle = color; xr.lineWidth = ancho; xr.globalAlpha = alfa || 1; xr.beginPath();
        lista.forEach(function (l) { xr.moveTo(l[0][0], l[0][1]); for (var i = 1; i < l.length; i++) xr.lineTo(l[i][0], l[i][1]); });
        xr.stroke(); xr.globalAlpha = 1;
    }
    pintar(MAPA.mid, "#2a58ad", 4);
    pintar(MAPA.major, "#3b7bff", 10, 0.2);
    pintar(MAPA.major, "#6ea8ff", 4.6);

    // ---- inclinación sintética: cuánto gira la carretera justo en cada punto (rectas = 0) ----
    var acc = [0]; for (var q = 1; q < n; q++) acc.push(acc[q - 1] + Math.hypot(R[q][0] - R[q - 1][0], R[q][1] - R[q - 1][1]));
    // giro en grados mirando 4 puntos (~24 px) a cada lado: con más distancia, las rectas cogen el color de la curva
    // siguiente y las curvas enlazadas se anulan entre sí
    var giro = R.map(function (b, i) {
        var a = R[Math.max(0, i - 4)], c = R[Math.min(n - 1, i + 4)];
        if (a === b || c === b) return 0;
        var d = Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]);
        while (d > Math.PI) d -= 2 * Math.PI; while (d < -Math.PI) d += 2 * Math.PI;
        return d * 180 / Math.PI;
    });
    var inS = giro.map(function (_, i) {
        // suavizado corto con los puntos vecinos, para que el color no parpadee
        var suma = 0, pesos = 0;
        for (var d = -3; d <= 3; d++) { var w = Math.exp(-d * d / 2); suma += giro[Math.max(0, Math.min(n - 1, i + d))] * w; pesos += w; }
        var g = suma / pesos, lean = Math.min(45, 49.5 * (1 - Math.exp(-Math.max(0, Math.abs(g) - 4) * 0.8 / 45)));
        return g < 0 ? -lean : lean;
    });
    var KM = 24.7 / acc[n - 1];

    // ---- ruta en baldosas pequeñas (solo se vuelve a subir la que cambia) ----
    var capaR = document.createElement("div"); plano.appendChild(capaR);
    // punto blanco: la moto, en la cabeza de la ruta
    var punto = document.createElement("div");
    punto.style.cssText = "position:absolute;left:-8px;top:-8px;width:16px;height:16px;border-radius:50%;background:#fff;box-shadow:0 0 0 6px rgba(255,255,255,.26);will-change:transform;z-index:3";
    plano.appendChild(punto);
    function ponerPunto(x, y) { punto.style.transform = "translate3d(" + x + "px," + y + "px,0)"; }
    var escena = cam.parentNode;                      // .mapa-escena: se funde a negro al acabar el recorrido
    escena.style.transition = "opacity 1.2s ease";
    var T = 480, baldosas = {};
    function baldosa(tx, ty) {
        var k = tx + "," + ty, t = baldosas[k];
        if (!t) {
            var c = document.createElement("canvas"); c.width = c.height = Math.round(T * KR);
            c.style.cssText = "position:absolute;left:" + tx * T + "px;top:" + ty * T + "px;width:" + T + "px;height:" + T + "px";
            capaR.appendChild(c); t = baldosas[k] = { c: c, x: c.getContext("2d") }; t.x.lineCap = "round";
        }
        return t;
    }
    function seg(a, b, c0, c1) {
        var m = 10, x0 = Math.min(a[0], b[0]) - m, x1 = Math.max(a[0], b[0]) + m, y0 = Math.min(a[1], b[1]) - m, y1 = Math.max(a[1], b[1]) + m;
        for (var ty = Math.floor(y0 / T); ty <= Math.floor(y1 / T); ty++)
            for (var tx = Math.floor(x0 / T); tx <= Math.floor(x1 / T); tx++) {
                var x = baldosa(tx, ty).x;
                x.setTransform(KR, 0, 0, KR, -tx * T * KR, -ty * T * KR);
                var g = x.createLinearGradient(a[0], a[1], b[0], b[1]); g.addColorStop(0, c0); g.addColorStop(1, c1);
                x.strokeStyle = g; x.lineWidth = 6.5; x.beginPath(); x.moveTo(a[0], a[1]); x.lineTo(b[0], b[1]); x.stroke();
            }
    }
    function limpiar() {
        Object.keys(baldosas).forEach(function (k) { var t = baldosas[k]; t.x.setTransform(1, 0, 0, 1, 0, 0); t.x.clearRect(0, 0, t.c.width, t.c.height); });
    }
    function pos(t) { var k = Math.min(n - 2, Math.floor(t)), u = t - k; return [R[k][0] + (R[k + 1][0] - R[k][0]) * u, R[k][1] + (R[k + 1][1] - R[k][1]) * u]; }

    // ---- cámara ----
    var cx = R[0][0], cy = R[0][1], rot = 0, prev = null, t0 = null, hudT = 0;
    var D = 50000, activo = false, vivo = true;
    function camara() {
        plano.style.transform = "translate3d(" + (-cx) + "px," + (-cy) + "px,0)";
        cam.style.transform = "perspective(900px) rotateX(60deg) rotateZ(" + (-rot) + "deg) scale(2.3)";
    }
    function datos(i, p) {
        var s = inS[i];
        elI.textContent = Math.abs(s).toFixed(0) + "°" + (s > 3 ? " →" : s < -3 ? " ←" : ""); elI.style.color = colorTumbada(s);
        elD.textContent = (acc[i] * KM).toFixed(1).replace(".", ",") + " km";
    }

    // ---- versión quieta: ruta entera, cámara a mitad de camino ----
    function estatico() {
        activo = false; limpiar(); escena.style.opacity = "1";
        for (var i = 0; i < n - 1; i++) seg(R[i], R[i + 1], colorTumbada(inS[i]), colorTumbada(inS[i + 1]));
        var m = Math.floor(n * 0.5); cx = R[m][0]; cy = R[m][1];
        var a = R[Math.min(n - 1, m + 80)]; rot = Math.atan2(a[0] - cx, -(a[1] - cy)) * 180 / Math.PI;
        ponerPunto(R[m][0], R[m][1]); camara(); datos(m, 0.5);
        document.documentElement.classList.add("mapa-quieto");
    }

    // ---- animación ----
    var frames = 0, medidoDesde = 0, medido = false;
    function f(now) {
        if (!activo || !vivo) return;
        if (t0 === null) { t0 = now; medidoDesde = now; }
        var e = Math.max(0, ((now - t0) % (D + 3500)) / D), p = Math.min(1, e), fl = p * (n - 1), i = Math.min(n - 2, Math.floor(fl));
        // acabada la ruta: se deja ver un momento y se funde a negro; al volver a empezar se recoloca la cámara oculta
        if (e > 1 + 1500 / D) escena.style.opacity = "0";
        if (prev !== null && fl < prev - 1) {
            limpiar(); prev = null;
            cx = R[0][0]; cy = R[0][1]; var a0 = R[Math.min(n - 1, 40)]; rot = Math.atan2(a0[0] - cx, -(a0[1] - cy)) * 180 / Math.PI;
            escena.style.opacity = "1";
        }
        if (prev === null) prev = fl;
        if (fl > prev) { var t = prev; while (t < fl) { var nx = Math.min(fl, Math.floor(t) + 1); var k0 = Math.min(n - 2, Math.floor(t)); seg(pos(t), pos(nx), colorTumbada(inS[k0] + (inS[k0 + 1] - inS[k0]) * (t - k0)), colorTumbada(inS[k0] + (inS[k0 + 1] - inS[k0]) * (nx - k0))); t = nx; } }
        prev = fl;
        var hx = pos(fl)[0], hy = pos(fl)[1];
        ponerPunto(hx, hy);
        cx += (hx - cx) * 0.06; cy += (hy - cy) * 0.06;
        var a = R[Math.min(n - 1, i + 40)], want = Math.atan2(a[0] - hx, -(a[1] - hy)) * 180 / Math.PI, dd = ((want - rot + 540) % 360) - 180;
        rot += dd * 0.02;
        camara();
        if (now - hudT > 100) { hudT = now; datos(i, p); }
        // equipo lento: si en el primer segundo y medio no llega a ~24 fps, se deja quieto
        frames++;
        if (!medido && now - medidoDesde > 1500) { medido = true; if (frames / ((now - medidoDesde) / 1000) < 24) { estatico(); return; } }
        requestAnimationFrame(f);
    }
    function arrancar() { if (activo || !vivo) return; activo = true; requestAnimationFrame(f); }

    // ---- mapa secundario (carretera de cuatro colores): mismas carreteras, ruta dibujándose una vez al verse ----
    var quietoPref = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    // c: lienzo; i0..i1: tramo de la ruta; o: { margen, trazo, dur, chips (contenedor de avisos de curva) }
    function mapaCanvas(c, i0, i1, o) {
        var x = c.getContext("2d"), hecho = false;
        function iniciar() {
            if (hecho) return; hecho = true;
            var dpr = Math.min(window.devicePixelRatio || 1, 2), w = c.clientWidth, h = c.clientHeight;
            c.width = Math.round(w * dpr); c.height = Math.round(h * dpr);
            var x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
            for (var k = i0; k <= i1; k++) { var q = R[k]; x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }
            var m = o.margen, sc = (o.ajustar ? Math.min : Math.max)(w / (x1 - x0 + 2 * m), h / (y1 - y0 + 2 * m)) * dpr;
            var ox = c.width / 2 - (x0 + x1) / 2 * sc, oy = c.height / 2 - (y0 + y1) / 2 * sc;
            x.setTransform(sc, 0, 0, sc, ox, oy);
            x.lineCap = x.lineJoin = "round";
            function lineas(lista, color, ancho, alfa) {
                x.strokeStyle = color; x.lineWidth = ancho / sc * dpr; x.globalAlpha = alfa; x.beginPath();
                lista.forEach(function (l) { x.moveTo(l[0][0], l[0][1]); for (var i = 1; i < l.length; i++) x.lineTo(l[i][0], l[i][1]); });
                x.stroke(); x.globalAlpha = 1;
            }
            lineas(MAPA.mid, "#2a58ad", o.calle[0], 0.7); lineas(MAPA.major, "#4d86e6", o.calle[1], 0.9);
            function tramo(i) {
                var a = R[i], b = R[i + 1], g = x.createLinearGradient(a[0], a[1], b[0], b[1]);
                g.addColorStop(0, colorTumbada(inS[i])); g.addColorStop(1, colorTumbada(inS[i + 1]));
                x.strokeStyle = g; x.lineWidth = o.trazo / sc * dpr; x.beginPath(); x.moveTo(a[0], a[1]); x.lineTo(b[0], b[1]); x.stroke();
            }
            function punta() { var q = R[i1]; x.fillStyle = "#fff"; x.beginPath(); x.arc(q[0], q[1], (o.trazo + 2) / sc * dpr, 0, 7); x.fill(); }
            // avisos de curva: los tres picos de inclinación del tramo, separados entre sí
            var avisos = [];
            if (o.chips) {
                var cand = [];
                for (var k2 = i0 + 2; k2 < i1 - 2; k2++) { var v = Math.abs(inS[k2]); if (v >= 22 && v >= Math.abs(inS[k2 - 1]) && v >= Math.abs(inS[k2 + 1])) cand.push(k2); }
                cand.sort(function (p, q2) { return Math.abs(inS[q2]) - Math.abs(inS[p]); });
                cand.forEach(function (k3) { if (avisos.length < 3 && avisos.every(function (u) { return Math.abs(acc[u] - acc[k3]) > 260; })) avisos.push(k3); });
                avisos.sort(function (p, q2) { return p - q2; });
                o.chips.innerHTML = "";
                avisos = avisos.map(function (k4) {
                    var e = document.createElement("span"), v = inS[k4];
                    e.className = "mr-chip";
                    e.style.left = ((R[k4][0] * sc + ox) / c.width * 100) + "%"; e.style.top = ((R[k4][1] * sc + oy) / c.height * 100) + "%";
                    e.style.setProperty("--c", colorTumbada(v));
                    e.textContent = Math.abs(v).toFixed(0) + "° " + (v < 0 ? "←" : "→");
                    o.chips.appendChild(e); return { k: k4, e: e };
                });
            }
            if (quietoPref) { for (var i = i0; i < i1; i++) tramo(i); punta(); avisos.forEach(function (u) { u.e.classList.add("on"); }); return; }
            var t0 = null, hi = i0;
            (function paso(now) {
                if (t0 === null) t0 = now;
                var hasta = Math.min(i1, i0 + Math.floor((now - t0) / o.dur * (i1 - i0)));
                for (; hi < hasta; hi++) tramo(hi);
                avisos.forEach(function (u) { if (hi >= u.k) u.e.classList.add("on"); });
                if (hasta < i1) requestAnimationFrame(paso); else punta();
            })(performance.now());
        }
        if ("IntersectionObserver" in window) new IntersectionObserver(function (es, ob) { if (es[0].isIntersecting) { ob.disconnect(); iniciar(); } }, { threshold: 0.3 }).observe(c);
        else iniciar();
    }
    // la carretera de cuatro colores: el trozo de la ruta real que pasa por las cuatro bandas, con un encuadre apaisado
    var real = document.getElementById("mr-canvas");
    if (real) {
        var L = 1500, mejor = null;
        for (var i = 0; i < n; i += 10) {
            var j = i; while (j < n - 1 && acc[j] - acc[i] < L) j++;
            if (acc[j] - acc[i] < L * 0.9) break;
            var bd = [0, 0, 0, 0], sum = 0, cnt = 0, ax0 = 1e9, ax1 = -1e9, ay0 = 1e9, ay1 = -1e9;
            for (var k = i; k <= j; k += 2) {
                var av = Math.abs(inS[k]); bd[av < 15 ? 0 : av < 30 ? 1 : av < 40 ? 2 : 3]++; sum += av; cnt++;
                ax0 = Math.min(ax0, R[k][0]); ax1 = Math.max(ax1, R[k][0]); ay0 = Math.min(ay0, R[k][1]); ay1 = Math.max(ay1, R[k][1]);
            }
            var bandas = bd.filter(function (v) { return v >= 4; }).length;
            var pts = bandas * 1000 + sum / cnt * 10 - Math.abs(Math.log(((ax1 - ax0) || 1) / ((ay1 - ay0) || 1) / 1.2)) * 250;
            if (!mejor || pts > mejor.pts) mejor = { i: i, j: j, pts: pts };
        }
        if (mejor) mapaCanvas(real, mejor.i, mejor.j, { margen: 115, trazo: 4.5, dur: 6000, calle: [2.4, 3.6], chips: document.getElementById("mr-chips"), ajustar: true });
    }

    var quieto = window.matchMedia("(prefers-reduced-motion: reduce)").matches || window.matchMedia("(max-width: 700px)").matches;
    if (quieto) { estatico(); return; }
    arrancar();
    // no gastar nada cuando el hero no se ve
    if ("IntersectionObserver" in window) {
        new IntersectionObserver(function (es) {
            es.forEach(function (en) { if (en.isIntersecting) { if (!document.documentElement.classList.contains("mapa-quieto")) { activo = false; arrancar(); } } else activo = false; });
        }).observe(document.querySelector(".hero-noche"));
    }
})();
