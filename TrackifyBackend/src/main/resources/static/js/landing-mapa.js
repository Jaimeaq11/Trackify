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
    var elI = document.getElementById("hd-i"), elV = document.getElementById("hd-v"), elD = document.getElementById("hd-d");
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

    // ---- inclinación sintética: cuánto gira la carretera en ~100 px de recorrido (rectas = 0) ----
    var acc = [0]; for (var q = 1; q < n; q++) acc.push(acc[q - 1] + Math.hypot(R[q][0] - R[q - 1][0], R[q][1] - R[q - 1][1]));
    function enDist(t) {
        t = Math.max(0, Math.min(acc[n - 1], t)); var lo = 0; while (lo < n - 2 && acc[lo + 1] < t) lo++;
        var u = (t - acc[lo]) / Math.max(1e-6, acc[lo + 1] - acc[lo]);
        return [R[lo][0] + (R[lo + 1][0] - R[lo][0]) * u, R[lo][1] + (R[lo + 1][1] - R[lo][1]) * u];
    }
    var inS = R.map(function (_, i) {
        var a = enDist(acc[i] - 100), b = enDist(acc[i]), c = enDist(acc[i] + 100);
        var d = Math.atan2(c[1] - b[1], c[0] - b[0]) - Math.atan2(b[1] - a[1], b[0] - a[0]);
        while (d > Math.PI) d -= 2 * Math.PI; while (d < -Math.PI) d += 2 * Math.PI;
        var g = Math.abs(d) * 180 / Math.PI, lean = Math.min(45, Math.max(0, g - 12) * 0.45);
        return d < 0 ? -lean : lean;
    });
    var KM = 24.7 / acc[n - 1];

    // ---- ruta en baldosas pequeñas (solo se vuelve a subir la que cambia) ----
    var capaR = document.createElement("div"); plano.appendChild(capaR);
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
        elV.textContent = (55 + 32 * Math.sin(p * 29) * Math.cos(p * 7)).toFixed(0) + " km/h";
        elD.textContent = (acc[i] * KM).toFixed(1).replace(".", ",") + " km";
    }

    // ---- versión quieta: ruta entera, cámara a mitad de camino ----
    function estatico() {
        activo = false; limpiar();
        for (var i = 0; i < n - 1; i++) seg(R[i], R[i + 1], colorTumbada(inS[i]), colorTumbada(inS[i + 1]));
        var m = Math.floor(n * 0.5); cx = R[m][0]; cy = R[m][1];
        var a = R[Math.min(n - 1, m + 80)]; rot = Math.atan2(a[0] - cx, -(a[1] - cy)) * 180 / Math.PI;
        camara(); datos(m, 0.5);
        document.documentElement.classList.add("mapa-quieto");
    }

    // ---- animación ----
    var frames = 0, medidoDesde = 0, medido = false;
    function f(now) {
        if (!activo || !vivo) return;
        if (t0 === null) { t0 = now; medidoDesde = now; }
        var e = Math.max(0, ((now - t0) % (D + 3500)) / D), p = Math.min(1, e), fl = p * (n - 1), i = Math.min(n - 2, Math.floor(fl));
        if (prev !== null && fl < prev - 1) { limpiar(); prev = null; }
        if (prev === null) prev = fl;
        if (fl > prev) { var t = prev; while (t < fl) { var nx = Math.min(fl, Math.floor(t) + 1); var k0 = Math.min(n - 2, Math.floor(t)); seg(pos(t), pos(nx), colorTumbada(inS[k0] + (inS[k0 + 1] - inS[k0]) * (t - k0)), colorTumbada(inS[k0] + (inS[k0 + 1] - inS[k0]) * (nx - k0))); t = nx; } }
        prev = fl;
        var hx = pos(fl)[0], hy = pos(fl)[1];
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
