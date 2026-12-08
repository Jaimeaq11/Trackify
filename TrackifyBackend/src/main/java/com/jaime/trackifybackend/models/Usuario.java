package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Entity // 1. Dice: "Esto es una tabla de base de datos"
@Table(name = "usuarios") // 2. Dice: "La tabla en Supabase se llamará 'usuarios'"
@Data // 3. Lombok: Crea Getters, Setters, toString, equals automáticamente
@NoArgsConstructor // 4. Crea constructor vacío (obligatorio para JPA)
@AllArgsConstructor // 5. Crea constructor con todoo

public class Usuario {

    @Id // Esto es la Primary Key
    @GeneratedValue(strategy = GenerationType.IDENTITY) // Esto es Auto-Increment (Serial)
    private Long id;

    @Column(nullable = true)
    private String nombre;

    @Column(nullable = false, unique = true)
    @NotBlank(message = "El email no puede estar vacio")
    @Email(message = "Formato de email incorrecto")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    @JsonIgnore
    private String contrasenia;

    @Column(length = 250)
    private String biografia;

    private String fotoURL;
    private String pais;

    private boolean onboardingCompletado = false;
    private String rol = "usuario";

    // Cascada: al eliminar la cuenta se borran también sus motos y rutas
    // (y cada ruta borra sus puntos de telemetría)
    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Moto> moto;

    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Ruta> rutas;
}