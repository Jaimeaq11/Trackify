package com.jaime.trackifybackend.comunidad.modelos;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Aviso de un usuario sobre una publicación o una cuenta. Guarda ids sueltos, sin enlazar, para sobrevivir a lo que se borre. */
@Entity
@Table(name = "denuncia")
@Getter
@Setter
@NoArgsConstructor
public class Denuncia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public enum Motivo {
        CONDUCCION_PELIGROSA("Conducción peligrosa"), CONTENIDO_OFENSIVO("Contenido ofensivo"), ACOSO("Acoso"),
        DATOS_PERSONALES("Datos personales"), SPAM("Spam"), OTRO("Otro motivo");

        public final String texto;

        Motivo(String texto) {
            this.texto = texto;
        }
    }

    public enum Estado { PENDIENTE, RETIRADA, SUSPENDIDA, DESESTIMADA }

    /** Vacío si quien denunció borró su cuenta. */
    private Long denuncianteId;

    @Column(nullable = false)
    private Long denunciadoId;

    /** Vacío si se denuncia la cuenta entera. */
    private Long publicacionId;

    /** Copia del @usuario y del texto en el momento de denunciar. */
    @Column(nullable = false, length = 20)
    private String nombreDenunciado;

    @Column(columnDefinition = "text")
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Motivo motivo;

    @Column(length = 500)
    private String comentario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Estado estado = Estado.PENDIENTE;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
}
