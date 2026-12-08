package com.jaime.trackifybackend.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Formulario de registro de la web. */
@Data
public class RegistroUsuarioDTO {

    @NotBlank(message = "Dinos cómo te llamas")
    @Size(max = 60, message = "Máximo 60 caracteres")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "Introduce un correo válido")
    private String email;

    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    private String contrasenia = "";

    private String confirmarContrasenia = "";
}
