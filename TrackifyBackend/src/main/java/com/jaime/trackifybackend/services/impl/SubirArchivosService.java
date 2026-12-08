package com.jaime.trackifybackend.services.impl;

import com.jaime.trackifybackend.services.ISubirArchivosService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class SubirArchivosService implements ISubirArchivosService {

    private final String UPLOADS_FOLDER = "uploads";

    @Override
    public String copiar(MultipartFile file) throws IOException {

        String uniqueFilename = UUID.randomUUID().toString() + "_" + file.getOriginalFilename();
        Path rootPath = Paths.get(UPLOADS_FOLDER).resolve(uniqueFilename);
        Files.copy(file.getInputStream(), rootPath);
        return uniqueFilename;
    }

    @Override
    public boolean borrar(String filename) {
        return false;
    }
}
