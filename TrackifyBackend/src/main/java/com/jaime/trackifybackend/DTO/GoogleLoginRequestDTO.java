package com.jaime.trackifybackend.DTO;

import lombok.Data;

@Data
public class GoogleLoginRequestDTO {
    // ID token que devuelve Credential Manager en el móvil
    private String idToken;
}
