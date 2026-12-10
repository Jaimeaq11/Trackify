package com.jaime.trackifybackend.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint público para mantener despierto el servidor.
 * Lo llama un cron externo (cron-job.org / UptimeRobot) cada 10 min para que Render no lo duerma,
 * y la app al abrirse para ir despertándolo mientras el usuario entra.
 * Hace una consulta mínima a la BD para que Supabase tampoco se pause por inactividad.
 */
@RestController
public class PingController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/api/ping")
    public ResponseEntity<String> ping() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok("ok");
        } catch (Exception e) {
            // El servidor está vivo pero la BD no responde (p. ej. Supabase pausada)
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("bd no disponible");
        }
    }
}
