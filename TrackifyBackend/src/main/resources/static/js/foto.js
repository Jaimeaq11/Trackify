/*
 * Foto de perfil: al elegir una imagen se abre el encuadre (círculo fijo, se mueve y amplía la foto),
 * se recorta en cuadrado y se reduce a 512 px en el navegador, igual que en la app. Así se sube un JPG ligero.
 */
(function () {
    "use strict";

    const TAM = 512;
    const input = document.getElementById("foto");
    const preview = document.getElementById("foto-preview");
    const quitar = document.getElementById("quitar-foto");
    const btnQuitar = document.getElementById("btn-quitar-foto");
    if (!input || !preview) return;

    function ponerImagen(src) {
        let img = preview.querySelector("img");
        if (!img) {
            img = document.createElement("img");
            img.alt = "";
            preview.appendChild(img);
        }
        img.src = src;
    }

    input.addEventListener("change", () => {
        const archivo = input.files && input.files[0];
        if (!archivo) return;
        if (!archivo.type.startsWith("image/")) {
            alert("Elige una imagen (JPG, PNG o WebP).");
            input.value = "";
            return;
        }

        const url = URL.createObjectURL(archivo);
        const img = new Image();
        img.onload = () => {
            encuadrar(img, url, (canvas) => {
                canvas.toBlob((blob) => {
                    if (!blob) return;
                    // Se sustituye el archivo del input por el recorte
                    const recorte = new File([blob], "avatar.jpg", { type: "image/jpeg" });
                    const dt = new DataTransfer();
                    dt.items.add(recorte);
                    input.files = dt.files;
                    ponerImagen(canvas.toDataURL("image/jpeg", 0.9));
                    quitar.value = "false";
                }, "image/jpeg", 0.9);
            }, () => { input.value = ""; });
        };
        img.onerror = () => { URL.revokeObjectURL(url); alert("No se pudo leer la imagen."); input.value = ""; };
        img.src = url;
    });

    /*
     * Diálogo de encuadre: el círculo se queda quieto y se mueve y amplía la foto
     * (arrastrando, con la rueda o con el control de zoom), como en la app.
     */
    function encuadrar(img, url, alAceptar, alCancelar) {
        const CAJA = 280;                       // lado del recuadro en pantalla
        const base = Math.max(CAJA / img.naturalWidth, CAJA / img.naturalHeight); // la foto cubre el círculo
        let zoom = 1, x = 0, y = 0;             // x, y: desplazamiento del centro de la foto en px de pantalla

        const dlg = document.createElement("dialog");
        dlg.className = "dialogo";
        dlg.innerHTML =
            '<div class="dialogo-cuerpo"><h2>Encuadra tu foto</h2>' +
            '<p class="texto">Arrastra para moverla y usa el control para ampliarla.</p>' +
            '<div class="encuadre" style="width:' + CAJA + 'px;height:' + CAJA + 'px"><img alt="" draggable="false"><span class="encuadre-aro"></span></div>' +
            '<input class="encuadre-zoom" type="range" min="1" max="4" step="0.01" value="1" aria-label="Ampliar"></div>' +
            '<div class="dialogo-acciones"><button type="button" class="btn btn-fantasma" data-no>Cancelar</button>' +
            '<button type="button" class="btn btn-primario" data-si>Usar foto</button></div>';
        document.body.appendChild(dlg);
        const marco = dlg.querySelector(".encuadre");
        const vista = marco.querySelector("img");
        const rango = dlg.querySelector(".encuadre-zoom");
        vista.src = url;

        function limitar() {
            const w = img.naturalWidth * base * zoom, h = img.naturalHeight * base * zoom;
            const mx = (w - CAJA) / 2, my = (h - CAJA) / 2;
            x = Math.max(-mx, Math.min(mx, x));
            y = Math.max(-my, Math.min(my, y));
        }
        function pintar() {
            limitar();
            vista.style.width = img.naturalWidth * base * zoom + "px";
            vista.style.height = img.naturalHeight * base * zoom + "px";
            vista.style.transform = "translate(calc(-50% + " + x + "px), calc(-50% + " + y + "px))";
        }
        pintar();

        let arrastre = null;
        marco.addEventListener("pointerdown", (e) => {
            arrastre = { px: e.clientX, py: e.clientY, x, y };
            marco.setPointerCapture(e.pointerId);
        });
        marco.addEventListener("pointermove", (e) => {
            if (!arrastre) return;
            x = arrastre.x + e.clientX - arrastre.px;
            y = arrastre.y + e.clientY - arrastre.py;
            pintar();
        });
        marco.addEventListener("pointerup", () => { arrastre = null; });
        marco.addEventListener("wheel", (e) => {
            e.preventDefault();
            zoom = Math.max(1, Math.min(4, zoom - e.deltaY * 0.002));
            rango.value = zoom;
            pintar();
        }, { passive: false });
        rango.addEventListener("input", () => { zoom = parseFloat(rango.value); pintar(); });

        function cerrar() { dlg.close(); dlg.remove(); URL.revokeObjectURL(url); }
        dlg.querySelector("[data-no]").addEventListener("click", () => { cerrar(); alCancelar(); });
        dlg.addEventListener("cancel", () => { URL.revokeObjectURL(url); dlg.remove(); alCancelar(); });
        dlg.querySelector("[data-si]").addEventListener("click", () => {
            // Parte de la foto original que cae dentro del recuadro
            const escala = base * zoom;
            const lado = CAJA / escala;
            const ox = img.naturalWidth / 2 - x / escala - lado / 2;
            const oy = img.naturalHeight / 2 - y / escala - lado / 2;
            const canvas = document.createElement("canvas");
            canvas.width = canvas.height = Math.min(TAM, Math.round(lado));
            canvas.getContext("2d").drawImage(img, ox, oy, lado, lado, 0, 0, canvas.width, canvas.height);
            cerrar();
            alAceptar(canvas);
        });
        dlg.showModal();
    }

    if (btnQuitar) {
        btnQuitar.addEventListener("click", () => {
            const img = preview.querySelector("img");
            if (img) img.remove();
            input.value = "";
            quitar.value = "true";
        });
    }
})();
