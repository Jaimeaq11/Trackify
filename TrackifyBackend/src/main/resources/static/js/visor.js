/* Visor de fotos de la ruta: pantalla completa, flechas, cerrar y eliminar (con diálogo, sin confirm()) */
(function () {
    "use strict";
    const visor = document.getElementById("visor");
    if (!visor) return;
    const botones = Array.from(document.querySelectorAll(".abrir-foto"));
    const img = document.getElementById("visor-img");
    const pos = document.getElementById("visor-pos");
    const base = document.getElementById("fotos").dataset.base;
    let actual = 0;

    const mostrar = (i) => {
        actual = (i + botones.length) % botones.length;
        img.src = botones[actual].dataset.url;
        pos.textContent = (actual + 1) + " / " + botones.length;
        visor.classList.toggle("una", botones.length < 2);
    };
    botones.forEach((b, i) => b.addEventListener("click", () => { mostrar(i); visor.showModal(); }));
    document.getElementById("visor-ant").addEventListener("click", () => mostrar(actual - 1));
    document.getElementById("visor-sig").addEventListener("click", () => mostrar(actual + 1));
    visor.querySelectorAll("[data-cerrar]").forEach((b) => b.addEventListener("click", () => visor.close()));
    visor.addEventListener("click", (e) => { if (e.target === visor) visor.close(); });
    visor.addEventListener("keydown", (e) => {
        if (e.key === "ArrowLeft") mostrar(actual - 1);
        if (e.key === "ArrowRight") mostrar(actual + 1);
    });
    document.getElementById("visor-borrar").addEventListener("click", () => {
        document.getElementById("form-eliminar-foto").action = base + "/" + botones[actual].dataset.id + "/eliminar";
        document.getElementById("dialogo-eliminar-foto").showModal();
    });

    // Al elegir fotos se suben solas
    const nueva = document.getElementById("foto-nueva");
    if (nueva) nueva.addEventListener("change", () => nueva.form.submit());
})();
