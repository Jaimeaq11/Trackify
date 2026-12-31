package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.services.ErrorUsuario;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** En la API, un ErrorUsuario se devuelve con su código y el mensaje en texto (como el resto de errores). */
@RestControllerAdvice(basePackages = {"com.jaime.trackifybackend.controllers", "com.jaime.trackifybackend.comunidad"})
public class ErroresApi {

    @ExceptionHandler(ErrorUsuario.class)
    public ResponseEntity<String> errorUsuario(ErrorUsuario e) {
        return ResponseEntity.status(e.getEstado()).body(e.getMessage());
    }
}
