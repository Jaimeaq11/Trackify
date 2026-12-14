package com.jaime.trackifybackend.services;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JWTService {

    @Value("${jwt.secret}")
    private String claveSecreta;

    private static final long EXPIRACION_MS = 1000L * 60 * 60 * 24 * 30; // 30 días

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(claveSecreta.getBytes(StandardCharsets.UTF_8));
    }

    /** Nombre del dato del token con la versión de sesión del usuario (ver Usuario.versionSesion). */
    private static final String CLAVE_VERSION = "ver";

    public String generarToken(String email) {
        return generarToken(email, 0);
    }

    public String generarToken(String email, int versionSesion) {
        return Jwts.builder()
                .subject(email)
                .claim(CLAVE_VERSION, versionSesion)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRACION_MS))
                .signWith(getSigningKey())
                .compact();
    }

    public String extraerEmail(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    /** Versión de sesión guardada en el token; los tokens de antes de añadirla cuentan como 0. */
    public int extraerVersion(String token) {
        Integer version = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get(CLAVE_VERSION, Integer.class);
        return version == null ? 0 : version;
    }

    public boolean esTokenValido(String token) {
        try {
            extraerEmail(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}