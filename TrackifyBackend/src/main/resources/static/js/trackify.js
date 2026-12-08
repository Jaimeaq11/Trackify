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
    document.querySelectorAll(".menu-usuario").forEach((menu) => {
        document.addEventListener("click", (e) => { if (!menu.contains(e.target)) menu.removeAttribute("open"); });
        document.addEventListener("keydown", (e) => { if (e.key === "Escape") menu.removeAttribute("open"); });
    });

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

    // Historial: buscar por nombre y ordenar sin recargar
    const lista = document.getElementById("lista-rutas");
    const buscador = document.getElementById("buscar-ruta");
    const orden = document.getElementById("ordenar-rutas");
    if (lista && buscador && orden) {
        const items = Array.from(lista.children);
        const sinResultados = document.getElementById("sin-resultados");

        const filtrar = () => {
            const texto = buscador.value.trim().toLowerCase();
            let visibles = 0;
            items.forEach((li) => {
                const ok = li.dataset.nombre.includes(texto);
                li.classList.toggle("oculto", !ok);
                if (ok) visibles++;
            });
            sinResultados.classList.toggle("oculto", visibles > 0);
        };

        const ordenar = () => {
            const campo = orden.value;
            const ordenados = items.slice().sort((a, b) => {
                if (campo === "fecha") return 0; // ya vienen por fecha del servidor
                return parseFloat(b.dataset[campo]) - parseFloat(a.dataset[campo]);
            });
            (campo === "fecha" ? items : ordenados).forEach((li) => lista.appendChild(li));
        };

        buscador.addEventListener("input", filtrar);
        orden.addEventListener("change", ordenar);
    }
})();
