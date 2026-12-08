package com.jaime.trackifybackend.DTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {
    private String token;
    private String nombre;
    private String email;
    private String pais;
    private String biografia;
    private String fotoURL;
    private boolean onboardingCompletado;
}