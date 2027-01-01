package com.jaime.trackifybackend.comunidad;

import java.time.LocalDate;
import java.util.List;

/**
 * Todo lo que sale por /api/comunidad. Lo que no esté aquí no lo ve nadie: ni velocidad, ni duración, ni horas,
 * ni en qué curva fue la inclinación. Antes de añadir un campo, mirar la tabla "Qué ve cada uno" del diseño.
 */
public final class Respuestas {

    private Respuestas() {
    }

    public enum Relacion { YO, NINGUNA, SOLICITADO, SIGUIENDO }

    /** Cómo está uno mismo en la comunidad. */
    public record Estado(boolean dentro, String nombreUsuario, boolean publica, boolean suspendido, boolean normasPendientes, int solicitudes,
                         Visibilidad visibilidadNuevas) {
    }

    /** Con qué visibilidad salen elegidas las rutas nuevas. */
    public record Visibilidad(boolean publicar, boolean ensenarInclinacion) {
    }

    public record NombreLibre(boolean libre) {
    }

    /** Solo para su dueño, y sin el desvío. */
    public record Sitio(Long id, String nombre, double latitud, double longitud, int distanciaM) {
    }

    public record Motero(String nombreUsuario, String nombre, String fotoURL, Relacion relacion) {
    }

    /** Las rutas cuentan solo lo publicado. */
    public record Perfil(String nombreUsuario, String nombre, String fotoURL, String pais, String biografia, long rutas,
                         long seguidores, long seguidos, boolean publica, Relacion relacion, boolean puedeVer) {
    }

    public record FotoPublica(String url, String miniatura) {
    }

    /** Las inclinaciones van vacías si no se enseñan o no se midieron; la moto, sin su apodo. */
    public record PublicacionVista(Long id, Motero autor, String nombre, String descripcion, LocalDate fecha, long km, String moto,
                                   Double inclinacionIzquierda, Double inclinacionDerecha, String trazada, List<FotoPublica> fotos,
                                   long meGusta, boolean meGustaAMi) {
    }

    /** "siguiente" es lo que hay que mandar en antesDe para seguir; vacío si no hay más. */
    public record Pagina(List<PublicacionVista> publicaciones, Long siguiente) {
    }

    /** Si se enseña la inclinación va vacío cuando no está publicada. */
    public record Publicada(boolean publicada, Boolean ensenarInclinacion) {
    }
}
