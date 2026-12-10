package com.jaime.trackifybackend.DTO;

import lombok.Data;

/** Datos de una moto al crearla o editarla (JSON en la API, formulario en la web). */
@Data
public class MotoDTO {
    private String marca;
    private String modelo;
    private String apodo;
    private Integer anio;
    private Integer cilindrada;
    private String color;
    private Double potencia;
}
