package com.jaime.trackifybackend.services;

import org.springframework.http.HttpStatus;

/**
 * Error "esperado" que se le enseña al usuario tal cual (ej. "PIN incorrecto").
 * La API lo convierte en su código HTTP con el mensaje; la web lo muestra como aviso.
 */
public class ErrorUsuario extends RuntimeException {

    private final HttpStatus estado;

    public ErrorUsuario(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public static ErrorUsuario datos(String mensaje) {
        return new ErrorUsuario(HttpStatus.BAD_REQUEST, mensaje);
    }

    public static ErrorUsuario noEncontrado(String mensaje) {
        return new ErrorUsuario(HttpStatus.NOT_FOUND, mensaje);
    }

    public HttpStatus getEstado() {
        return estado;
    }
}
