function previewImage(event) {
    const input = event.target;
    const preview = document.getElementById('preview-image');
    const defaultContent = document.getElementById('default-content');

    if (input.files && input.files[0]) {
        const reader = new FileReader();

        reader.onload = function (e) {
            preview.src = e.target.result; // Asigna la imagen cargada al src
            preview.classList.remove('hidden'); // Muestra la imagen
            defaultContent.classList.add('hidden'); // Oculta el icono y texto
        }

        reader.readAsDataURL(input.files[0]); // Lee el archivo
    }
}