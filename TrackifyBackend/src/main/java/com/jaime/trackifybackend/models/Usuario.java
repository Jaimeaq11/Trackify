package com.jaime.trackifybackend.models;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.ToString;
import lombok.EqualsAndHashCode;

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

    /** Un admin puede bloquear la cuenta: no puede entrar ni usar la API hasta que se desbloquee. */
    private boolean bloqueado = false;

    /**
     * Correo confirmado con el enlace que se manda al registrarse. Solo el registro con correo
     * lo pone a false; las cuentas antiguas, las de Google y el admin quedan verificadas
     * (por eso el valor por defecto de la columna es true).
     */
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean verificado = true;

    /**
     * Sube cada vez que cambia la contraseña. Va dentro del JWT y en la sesión web:
     * si ya no coincide, esa sesión es de antes del cambio y se cierra (móvil y web).
     */
    @Column(nullable = false, columnDefinition = "integer default 0")
    private int versionSesion = 0;

    /** Día en que se creó la cuenta (las cuentas antiguas lo tienen vacío). */
    private LocalDate fechaRegistro;

    // ---------- Comunidad ----------

    /** El @usuario, en minúsculas; vacío mientras no entre en la comunidad. */
    @Column(unique = true, length = 20)
    private String nombreUsuario;

    /** Cuándo entró en la comunidad; vacío si no está. */
    private LocalDateTime comunidadDesde;

    /** Versión de las normas que aceptó. */
    private Integer normasAceptadas;

    /** Un admin le ha echado de la comunidad: sigue usando la app, pero ni ve ni le ven. */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean comunidadSuspendida = false;

    /** Cualquiera de la comunidad ve lo que publica, sin tener que aceptarle. */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean cuentaPublica = false;

    /** Con qué visibilidad salen elegidas sus rutas nuevas; las dos vacías si aún no lo ha elegido. */
    private Boolean publicarNuevas;
    private Boolean ensenarInclinacionNuevas;

    @PrePersist
    void alCrear() {
        if (fechaRegistro == null) fechaRegistro = LocalDate.now();
    }

    public boolean esAdmin() {
        return "admin".equalsIgnoreCase(rol);
    }

    // Cascada: al eliminar la cuenta se borran también sus motos y rutas
    // (y cada ruta borra sus puntos de telemetría)
    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<Moto> moto;

    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<Ruta> rutas;

    // Enlaces de "recuperar contraseña" pendientes: se borran con la cuenta
    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<TokenRecuperacion> tokensRecuperacion;

    // Enlaces de verificación del correo: también se borran con la cuenta
    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<TokenVerificacion> tokensVerificacion;
}