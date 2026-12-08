/*
 * Foto de perfil: al elegir una imagen se recorta en cuadrado (centrada) y se reduce a 512 px
 * en el navegador, igual que el recorte 1:1 de la app. Así se sube un JPG ligero.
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
            const lado = Math.min(img.naturalWidth, img.naturalHeight);
            const canvas = document.createElement("canvas");
            canvas.width = canvas.height = Math.min(TAM, lado);
            canvas.getContext("2d").drawImage(
                img,
                (img.naturalWidth - lado) / 2, (img.naturalHeight - lado) / 2, lado, lado,
                0, 0, canvas.width, canvas.height
            );
            URL.revokeObjectURL(url);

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
        };
        img.onerror = () => { URL.revokeObjectURL(url); alert("No se pudo leer la imagen."); input.value = ""; };
        img.src = url;
    });

    if (btnQuitar) {
        btnQuitar.addEventListener("click", () => {
            const img = preview.querySelector("img");
            if (img) img.remove();
            input.value = "";
            quitar.value = "true";
        });
    }
})();
