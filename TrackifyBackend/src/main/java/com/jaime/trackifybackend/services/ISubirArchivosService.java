package com.jaime.trackifybackend.services;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface ISubirArchivosService {
    String copiar(MultipartFile file) throws IOException;
    boolean borrar(String filename);
}
