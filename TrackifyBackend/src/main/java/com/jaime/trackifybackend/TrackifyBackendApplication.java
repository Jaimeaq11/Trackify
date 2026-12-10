package com.jaime.trackifybackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class TrackifyBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrackifyBackendApplication.class, args);
    }
}