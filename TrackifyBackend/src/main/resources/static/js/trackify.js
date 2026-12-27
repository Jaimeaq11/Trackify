/* Trackify – comportamiento común de todas las páginas (sin dependencias) */
(function () {
    "use strict";

    // Borde inferior en la navegación de la landing al hacer scroll
    const nav = document.getElementById("nav");
    if (nav) {
        const actualizar = () => nav.classList.toggle("con-borde", window.scrollY > 8);
        actualizar();
        window.addEventListener("scroll", actualizar, { passive: true });
    }

    // Menú de usuario: se cierra al pulsar fuera o con Escape
    document.querySelectorAll(".menu-usuario, .menu-mas").forEach((menu) => {
        document.addEventListener("click", (e) => { if (!menu.contains(e.target)) menu.removeAttribute("open"); });
        document.addEventListener("keydown", (e) => { if (e.key === "Escape") menu.removeAttribute("open"); });
    });

    // Ajustes: tema de la web (sistema, claro u oscuro), guardado en el navegador
    const selectorTema = document.getElementById("selector-tema");
    if (selectorTema) {
        const raiz = document.documentElement;
        const marcar = () => {
            const actual = raiz.getAttribute("data-tema") || "sistema";
            selectorTema.querySelectorAll("button").forEach((b) => b.classList.toggle("activa", b.dataset.tema === actual));
        };
        selectorTema.querySelectorAll("button").forEach((b) => b.addEventListener("click", () => {
            const tema = b.dataset.tema;
            try { if (tema === "sistema") localStorage.removeItem("tema"); else localStorage.setItem("tema", tema); } catch (e) { /* sin almacenamiento */ }
            if (tema === "sistema") raiz.removeAttribute("data-tema"); else raiz.setAttribute("data-tema", tema);
            marcar();
        }));
        marcar();
    }

    // Diálogos: data-abrir="id" abre, data-cerrar cierra, clic en el fondo cierra
    document.querySelectorAll("[data-abrir]").forEach((boton) => {
        boton.addEventListener("click", () => {
            const dialogo = document.getElementById(boton.dataset.abrir);
            if (dialogo) dialogo.showModal();
        });
    });
    document.querySelectorAll("dialog").forEach((dialogo) => {
        dialogo.querySelectorAll("[data-cerrar]").forEach((b) => b.addEventListener("click", () => dialogo.close()));
        dialogo.addEventListener("click", (e) => { if (e.target === dialogo) dialogo.close(); });
        // Evita dobles envíos
        dialogo.querySelectorAll("form").forEach((form) => form.addEventListener("submit", () => {
            const enviar = form.querySelector("[type=submit]");
            if (enviar) setTimeout(() => { enviar.disabled = true; }, 0);
        }));
    });

    // Confirmaciones: <form data-confirma="Título|Texto|Verbo"> abre un diálogo en rojo antes de enviar
    document.querySelectorAll("form[data-confirma]").forEach((form) => {
        const [titulo, texto, verbo] = form.dataset.confirma.split("|");
        const dialogo = document.createElement("dialog");
        dialogo.className = "dialogo";
        dialogo.innerHTML = '<div class="dialogo-cuerpo"><h2></h2><p class="texto"></p></div>' +
            '<div class="dialogo-acciones"><button class="btn btn-fantasma" type="button">Cancelar</button>' +
            '<button class="btn btn-peligro" type="button"></button></div>';
        dialogo.querySelector("h2").textContent = titulo;
        dialogo.querySelector(".texto").textContent = texto;
        const [cancelar, confirmar] = dialogo.querySelectorAll("button");
        confirmar.textContent = verbo;
        cancelar.addEventListener("click", () => dialogo.close());
        confirmar.addEventListener("click", () => { confirmar.disabled = true; form.submit(); });
        document.body.appendChild(dialogo);
        form.addEventListener("submit", (e) => { e.preventDefault(); dialogo.showModal(); });
    });

    // Contraseñas: botón con ojo para ver u ocultar lo que se escribe
    document.querySelectorAll('input[type="password"]').forEach((campo) => {
        const envoltorio = document.createElement("span");
        envoltorio.className = "campo-clave";
        campo.parentNode.insertBefore(envoltorio, campo);
        envoltorio.appendChild(campo);

        const boton = document.createElement("button");
        boton.type = "button";
        boton.className = "ver-clave";
        const pintar = () => {
            const visible = campo.type === "text";
            boton.setAttribute("aria-label", visible ? "Ocultar contraseña" : "Mostrar contraseña");
            boton.setAttribute("aria-pressed", String(visible));
            boton.innerHTML = '<svg class="i" aria-hidden="true"><use href="#' + (visible ? "i-ojo-no" : "i-ojo") + '"/></svg>';
        };
        boton.addEventListener("click", () => {
            campo.type = campo.type === "password" ? "text" : "password";
            pintar();
            campo.focus();
        });
        pintar();
        envoltorio.appendChild(boton);
    });

    // Contador de caracteres: data-contador="id-del-span"
    document.querySelectorAll("[data-contador]").forEach((campo) => {
        const salida = document.getElementById(campo.dataset.contador);
        const max = campo.getAttribute("maxlength");
        const pintar = () => { if (salida) salida.textContent = campo.value.length + " / " + max; };
        pintar();
        campo.addEventListener("input", pintar);
    });

    // Confirmación escribiendo una palabra: data-confirmar="ELIMINAR" data-boton="id"
    document.querySelectorAll("[data-confirmar]").forEach((campo) => {
        const boton = document.getElementById(campo.dataset.boton);
        campo.addEventListener("input", () => {
            boton.disabled = campo.value.trim().toUpperCase() !== campo.dataset.confirmar;
        });
    });

    // Historial: buscar, filtrar y ordenar sin recargar
    const lista = document.getElementById("lista-rutas");
    const buscador = document.getElementById("buscar-ruta");
    if (lista && buscador) {
        const items = Array.from(lista.children);
        const campo = (id) => document.getElementById(id);
        const orden = campo("ordenar-rutas"), fechas = campo("filtro-fechas"), origen = campo("filtro-origen");
        const moto = campo("filtro-moto"); // no está si solo hay una moto
        const desde = campo("fecha-desde"), hasta = campo("fecha-hasta");
        const limpiar = campo("limpiar-filtros"), cuantas = campo("cuantas-rutas");
        const total = cuantas.textContent;
        const controles = [buscador, orden, fechas, origen, moto, desde, hasta].filter(Boolean);
        // "Cádiz" y "cadiz" cuentan como lo mismo
        const sinTildes = (t) => t.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "");

        /** Primer y último día que entran, como "2026-12-19" (se comparan como texto). */
        const rango = () => {
            if (fechas.value === "elegir") return [desde.value, hasta.value];
            if (!fechas.value) return ["", ""];
            const [unidad, cuantos] = fechas.value.split("-"); // "dias-30", "meses-3"
            const d = new Date(), dia = d.getDate();
            if (unidad === "dias") {
                d.setDate(dia - (cuantos - 1)); // hoy cuenta como uno
            } else {
                d.setMonth(d.getMonth() - cuantos);
                if (d.getDate() !== dia) d.setDate(0); // ese mes no tiene ese día: el último que tenga
            }
            return [[d.getFullYear(), d.getMonth() + 1, d.getDate()].map((n) => String(n).padStart(2, "0")).join("-"), ""];
        };

        const filtrar = () => {
            campo("rango-fechas").classList.toggle("oculto", fechas.value !== "elegir");
            const texto = sinTildes(buscador.value.trim()), idMoto = moto ? moto.value : "";
            const [primero, ultimo] = rango();
            const filtra = Boolean(texto || idMoto || origen.value || primero || ultimo);
            let visibles = 0;
            items.forEach((li) => {
                const d = li.dataset;
                const ok = sinTildes(d.nombre).includes(texto)
                    && (!idMoto || d.moto === idMoto)
                    && (!origen.value || d.origen === origen.value)
                    && (!primero || d.fecha >= primero)
                    && (!ultimo || d.fecha <= ultimo);
                li.classList.toggle("oculto", !ok);
                if (ok) visibles++;
            });
            campo("sin-resultados").classList.toggle("oculto", visibles > 0);
            cuantas.textContent = filtra ? visibles + " de " + total : total;
            limpiar.classList.toggle("oculto", !filtra && !fechas.value && orden.value === "fecha");

            const clave = orden.value;
            const ordenados = clave === "fecha" ? items // ya vienen por fecha del servidor
                : items.slice().sort((a, b) => parseFloat(b.dataset[clave]) - parseFloat(a.dataset[clave]));
            ordenados.forEach((li) => lista.appendChild(li));
        };

        controles.forEach((c) => c.addEventListener("input", filtrar));
        limpiar.addEventListener("click", () => {
            controles.forEach((c) => { if (c.tagName === "SELECT") c.selectedIndex = 0; else c.value = ""; });
            filtrar();
        });
        filtrar(); // al volver atrás el navegador recuerda lo elegido
    }

    /* =====================================================
       Efectos visuales
       ===================================================== */
    const reducido = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    // Móvil/tablet: el medidor de la landing va a 30 fps
    const conRaton = window.matchMedia("(hover: hover) and (pointer: fine)").matches;

    // Contador: anima el primer número del texto (formato español: 1.234,5) desde 0
    const contar = (el) => {
        const texto = el.textContent;
        const m = texto.match(/\d[\d.]*(?:,\d+)?/);
        if (!m || reducido) return;
        const bruto = m[0];
        const decimales = bruto.includes(",") ? bruto.split(",")[1].length : 0;
        const fin = parseFloat(bruto.replace(/\./g, "").replace(",", "."));
        if (!fin) return;
        const antes = texto.slice(0, m.index);
        const despues = texto.slice(m.index + bruto.length);
        const fmt = new Intl.NumberFormat("es-ES", { minimumFractionDigits: decimales, maximumFractionDigits: decimales });
        const inicio = performance.now();
        const paso = (ahora) => {
            const p = Math.min((ahora - inicio) / 1400, 1);
            el.textContent = antes + fmt.format(fin * (1 - Math.pow(1 - p, 3))) + despues;
            if (p < 1) requestAnimationFrame(paso); else el.textContent = texto;
        };
        el.textContent = antes + fmt.format(0) + despues;
        requestAnimationFrame(paso);
    };

    // Aparecer al hacer scroll (.revelar) y lanzar contadores ([data-contar])
    const animables = document.querySelectorAll(".revelar, [data-contar]");
    if ("IntersectionObserver" in window) {
        const obs = new IntersectionObserver((entradas) => {
            entradas.forEach((e) => {
                if (!e.isIntersecting) return;
                e.target.classList.add("visible");
                if (e.target.hasAttribute("data-contar")) contar(e.target);
                obs.unobserve(e.target);
            });
        }, { threshold: 0.12, rootMargin: "0px 0px -40px 0px" });
        animables.forEach((el) => obs.observe(el));
    } else {
        animables.forEach((el) => el.classList.add("visible"));
    }

    // Cabina de la landing: medidor de tumbada simulado en directo
    const cabina = document.getElementById("cabina");
    if (cabina) iniciarCabina(cabina);

    function iniciarCabina(raiz) {
        const $ = (id) => document.getElementById(id);
        const moto = $("c-moto"), punto = $("c-punto"), eje = $("c-eje"), sombra = $("c-sombra");
        const marcaIzq = $("c-marca-izq"), marcaDer = $("c-marca-der");
        const txtAngulo = $("c-angulo"), txtLado = $("c-lado"), txtVel = $("c-vel");
        const txtIzq = $("c-max-izq"), txtDer = $("c-max-der"), linea = $("c-linea"), area = $("c-area");
        const CX = 200, CY = 230, R = 170, NS = "http://www.w3.org/2000/svg";

        const polar = (grados, r) => {
            const a = grados * Math.PI / 180;
            return [CX + r * Math.sin(a), CY - r * Math.cos(a)];
        };
        const css = (n) => getComputedStyle(document.documentElement).getPropertyValue(n).trim();
        const color = (abs) => css(abs < 15 ? "--t-baja" : abs < 30 ? "--t-media" : abs < 40 ? "--t-alta" : "--t-extrema");
        const fmt1 = (n) => n.toFixed(1).replace(".", ",");

        // Marcas y números del arco
        const marcas = $("c-marcas");
        for (let g = -60; g <= 60; g += 5) {
            const largo = g % 15 === 0 ? 12 : 6;
            const [x1, y1] = polar(g, R - 14), [x2, y2] = polar(g, R - 14 - largo);
            const l = document.createElementNS(NS, "line");
            l.setAttribute("x1", x1); l.setAttribute("y1", y1); l.setAttribute("x2", x2); l.setAttribute("y2", y2);
            l.setAttribute("stroke", "var(--texto-2)");
            l.setAttribute("stroke-width", g % 15 === 0 ? 2 : 1.2);
            marcas.appendChild(l);
            if (g % 15 === 0 && g !== 0 && Math.abs(g) < 60) {
                const [tx, ty] = polar(g, R + 18);
                const t = document.createElementNS(NS, "text");
                t.setAttribute("x", tx); t.setAttribute("y", ty + 4);
                t.setAttribute("text-anchor", "middle"); t.setAttribute("fill", "var(--texto-2)");
                t.setAttribute("font-size", "11"); t.setAttribute("font-family", "Figtree, sans-serif");
                t.textContent = Math.abs(g) + "°";
                marcas.appendChild(t);
            }
        }

        const ponerMarca = (el, grados) => {
            const [x1, y1] = polar(grados, R - 9), [x2, y2] = polar(grados, R + 9);
            el.setAttribute("x1", x1); el.setAttribute("y1", y1); el.setAttribute("x2", x2); el.setAttribute("y2", y2);
        };

        // Curvas encadenadas: mezcla de senos para que parezca una carretera de montaña
        const angulo = (t) => 41 * Math.sin(t * 0.55) * (0.62 + 0.38 * Math.sin(t * 0.17 + 1)) + 3 * Math.sin(t * 2.3);
        const muestras = [];
        let maxIzq = 0, maxDer = 0, ultimoTexto = 0, ultimoFotograma = 0, pendiente = false, activo = true;
        const msPorFotograma = conRaton ? 0 : 33; // ~30 fps en táctil
        const t0 = performance.now();

        function pintar(ahora) {
            pendiente = false;
            if (ahora - ultimoFotograma < msPorFotograma) { if (activo && !reducido) pedir(); return; }
            ultimoFotograma = ahora;
            const t = (ahora - t0) / 1000;
            const a = angulo(t), abs = Math.abs(a);
            const c = color(abs);

            moto.setAttribute("transform", `translate(${CX} ${CY}) rotate(${a.toFixed(2)})`);
            const [px, py] = polar(a, R);
            punto.setAttribute("cx", px); punto.setAttribute("cy", py);
            const [ex, ey] = polar(a, R - 20);
            eje.setAttribute("x2", ex); eje.setAttribute("y2", ey);
            sombra.setAttribute("cx", CX + a * 0.5);

            if (a < 0) maxIzq = Math.max(maxIzq, abs); else maxDer = Math.max(maxDer, abs);

            // Los textos se refrescan ~10 veces por segundo para que se puedan leer
            if (ahora - ultimoTexto > 100) {
                ultimoTexto = ahora;
                muestras.push(a);
                if (muestras.length > 150) muestras.shift();
                raiz.style.setProperty("--c-tumbada", c);
                txtAngulo.textContent = fmt1(abs);
                txtLado.textContent = abs < 3 ? "RECTO" : a < 0 ? "◀  IZQUIERDA" : "DERECHA  ▶";
                txtVel.textContent = Math.round(Math.max(38, 124 - abs * 1.6 + 8 * Math.sin(t * 0.4)));
                txtIzq.textContent = fmt1(maxIzq) + "°";
                txtDer.textContent = fmt1(maxDer) + "°";
                ponerMarca(marcaIzq, -maxIzq);
                ponerMarca(marcaDer, maxDer);

                const paso = 300 / 149;
                let d = "";
                muestras.forEach((v, i) => { d += (i ? "L" : "M") + (i * paso).toFixed(1) + " " + (25 - v / 50 * 22).toFixed(1); });
                linea.setAttribute("d", d);
                area.setAttribute("d", d + `L${((muestras.length - 1) * paso).toFixed(1)} 25L0 25Z`);
            }
            if (activo && !reducido) pedir();
        }
        const pedir = () => { if (!pendiente) { pendiente = true; requestAnimationFrame(pintar); } };

        if (reducido) {
            for (let i = 0; i < 150; i++) muestras.push(angulo(i / 10));
            pintar(t0 + 2600);
            return;
        }
        // Solo se anima mientras la cabina está en pantalla
        if ("IntersectionObserver" in window) {
            new IntersectionObserver(([e]) => { activo = e.isIntersecting; if (activo) pedir(); }).observe(raiz);
        }
        pedir();
    }

    // Minimapas de las listas de rutas: la trazada reducida ("lat,lon,inclinación;…"), coloreada por inclinación.
    // Un hueco entre dos ";" es un corte: ahí no hubo GPS y no se dibuja línea
    document.querySelectorAll(".minimapa[data-trazada]").forEach((caja) => {
        const puntos = [];
        let corte = false;
        (caja.dataset.trazada || "").split(";").forEach((t) => {
            if (!t) { corte = true; return; }
            puntos.push([...t.split(",").map(Number), corte]);
            corte = false;
        });
        if (puntos.length < 2) return; // sin GPS se queda el icono
        const lat0 = puntos.reduce((a, p) => a + p[0], 0) / puntos.length;
        const kx = Math.cos(lat0 * Math.PI / 180);
        const xy = puntos.map((p) => [p[1] * kx, -p[0], p[2], p[3]]);
        const xs = xy.map((p) => p[0]), ys = xy.map((p) => p[1]);
        const x0 = Math.min(...xs), y0 = Math.min(...ys);
        const ancho = Math.max(Math.max(...xs) - x0, 1e-6), alto = Math.max(Math.max(...ys) - y0, 1e-6);
        const e = 80 / Math.max(ancho, alto), m = 10;
        const dx = m + (80 - ancho * e) / 2, dy = m + (80 - alto * e) / 2;
        const px = (p) => ((p[0] - x0) * e + dx).toFixed(1), py = (p) => ((p[1] - y0) * e + dy).toFixed(1);
        const franja = (g) => { g = Math.abs(g); return g < 15 ? "baja" : g < 30 ? "media" : g < 40 ? "alta" : "extrema"; };
        const ns = "http://www.w3.org/2000/svg";
        const svg = document.createElementNS(ns, "svg");
        svg.setAttribute("viewBox", "0 0 100 100");
        svg.setAttribute("aria-hidden", "true");
        // Cada tramo toma el color de la inclinación del punto al que llega; los vecinos del mismo color se juntan
        let d = "M" + px(xy[0]) + " " + py(xy[0]), color = null;
        const trazo = (c, dd) => {
            const path = document.createElementNS(ns, "path");
            path.setAttribute("d", dd);
            path.setAttribute("fill", "none");
            path.setAttribute("stroke", "var(--t-" + c + ")");
            path.setAttribute("stroke-width", "4");
            path.setAttribute("stroke-linecap", "round");
            path.setAttribute("stroke-linejoin", "round");
            svg.appendChild(path);
        };
        for (let i = 1; i < xy.length; i++) {
            if (xy[i][3]) {
                if (color) trazo(color, d);
                d = "M" + px(xy[i]) + " " + py(xy[i]); color = null;
                continue;
            }
            const c = franja(xy[i][2]);
            if (color && c !== color) { trazo(color, d); d = "M" + px(xy[i - 1]) + " " + py(xy[i - 1]); }
            color = c;
            d += "L" + px(xy[i]) + " " + py(xy[i]);
        }
        if (color) trazo(color, d);
        caja.replaceChildren(svg);
    });

    // Selectores de archivo ocultos: al elegir el archivo se envía su formulario
    document.querySelectorAll("input[type=file][data-autoenviar]").forEach((input) => {
        input.addEventListener("change", () => { if (input.files.length && input.form) input.form.submit(); });
    });
})();
