package com.jaime.trackifybackend.DTO;

import jakarta.validation.constraints.*; // O javax.validation
import lombok.Data; // Si usas Lombok, si no, pon getters y setters manuales
import org.springframework.web.multipart.MultipartFile;

@Data // Esto te crea getters y setters solos si tienes Lombok
public class RegistroUsuarioDTO {

    @NotBlank(message = "Introduce un nombre de usuario")
    //@Size(min = 3, max = 20, message = "Debe tener entre 3 y 20 caracteres")
    private String nombre;

    @NotBlank(message = "El email no puede estar vacío")
    @Email(message = "Introduce un email válido")
    private String email;

    private MultipartFile foto;

    //@NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    private String contrasenia;

    private String confirmarContrasenia;
}