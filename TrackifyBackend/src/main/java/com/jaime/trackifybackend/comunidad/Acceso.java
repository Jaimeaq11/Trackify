package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.modelos.Publicacion;
import com.jaime.trackifybackend.comunidad.modelos.Seguimiento;
import com.jaime.trackifybackend.comunidad.repositorios.BloqueoRepository;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.comunidad.repositorios.SeguimientoRepository;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.ErrorUsuario;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Quién puede ver qué en la comunidad. Todas las llamadas pasan por aquí.
 * Lo que no se puede ver "no existe" (404): así tampoco se sabe si alguien te ha bloqueado.
 */
@Component
public class Acceso {

    private final DetallesUsuarioService usuarios;
    private final UsuarioRepository usuarioRepository;
    private final SeguimientoRepository seguimientos;
    private final BloqueoRepository bloqueos;
    private final PublicacionRepository publicaciones;
    private final JdbcTemplate jdbc;

    public Acceso(DetallesUsuarioService usuarios, UsuarioRepository usuarioRepository, SeguimientoRepository seguimientos,
                  BloqueoRepository bloqueos, PublicacionRepository publicaciones, JdbcTemplate jdbc) {
        this.usuarios = usuarios;
        this.usuarioRepository = usuarioRepository;
        this.seguimientos = seguimientos;
        this.bloqueos = bloqueos;
        this.publicaciones = publicaciones;
        this.jdbc = jdbc;
    }

    /** Quien llama, esté o no en la comunidad. */
    public Usuario usuario(Authentication auth) {
        Usuario u = usuarios.usuarioActual(auth);
        if (u == null) throw new ErrorUsuario(HttpStatus.UNAUTHORIZED, "Inicia sesión");
        return u;
    }

    /** Está dentro y no suspendido, aunque le falte aceptar las normas nuevas. */
    public Usuario dentro(Authentication auth) {
        Usuario u = usuario(auth);
        if (u.isComunidadSuspendida()) throw prohibido("Tu cuenta está suspendida en la comunidad");
        if (u.getComunidadDesde() == null) throw prohibido("Entra en la comunidad para usarla");
        return u;
    }

    public Usuario miembro(Authentication auth) {
        Usuario u = dentro(auth);
        if (MiembroService.normasPendientes(u)) throw prohibido("Las normas han cambiado. Acéptalas para seguir.");
        return u;
    }

    public Usuario visible(Usuario mira, String nombreUsuario) {
        Usuario otro = porNombre(nombreUsuario);
        if (!seVen(mira, otro)) throw noExiste();
        return otro;
    }

    /** Sin mirar los bloqueos: solo para bloquear y desbloquear. */
    Usuario porNombre(String nombreUsuario) {
        return usuarioRepository.findByNombreUsuario(nombreUsuario.toLowerCase(Locale.ROOT)).orElseThrow(Acceso::noExiste);
    }

    private boolean seVen(Usuario mira, Usuario otro) {
        if (mira.getId().equals(otro.getId())) return true;
        return otro.getComunidadDesde() != null && !otro.isComunidadSuspendida() && !otro.isBloqueado()
                && !bloqueos.existsByBloqueadorIdAndBloqueadoId(mira.getId(), otro.getId())
                && !bloqueos.existsByBloqueadorIdAndBloqueadoId(otro.getId(), mira.getId());
    }

    public boolean puedeVerPublicaciones(Usuario mira, Usuario autor) {
        if (mira.getId().equals(autor.getId())) return true;
        return seVen(mira, autor) && (autor.isCuentaPublica()
                || seguimientos.findBySeguidorIdAndSeguidoId(mira.getId(), autor.getId())
                        .filter(s -> s.getEstado() == Seguimiento.Estado.ACEPTADO).isPresent());
    }

    /** Alguien cuyas publicaciones y listas puede ver. */
    public Usuario conAcceso(Usuario mira, String nombreUsuario) {
        Usuario autor = visible(mira, nombreUsuario);
        if (!puedeVerPublicaciones(mira, autor)) throw noExiste();
        return autor;
    }

    public Publicacion publicacionVisible(Usuario mira, Long id) {
        return publicaciones.paraVer(id, mira.getId())
                .filter(p -> puedeVerPublicaciones(mira, p.getAutor()))
                .orElseThrow(Acceso::noExiste);
    }

    /**
     * Dentro de una transacción, hace esperar a otra petición que toque a los mismos usuarios (un doble toque, o publicar
     * mientras se añade un sitio oculto). Siempre en el mismo orden, para que dos no se esperen entre sí.
     */
    void reservar(Long a, Long b) {
        jdbc.queryForList("select id from usuarios where id in (?, ?) order by id for update", Long.class, a, b);
    }

    void reservar(Long id) {
        reservar(id, id);
    }

    /** Tras {@link #reservar}: lo que hay ahora en la base de datos, no lo que se leyó al empezar la petición. */
    void sigueDentro(Long id) {
        Integer dentro = jdbc.queryForObject(
                "select count(*) from usuarios where id = ? and comunidad_desde is not null and comunidad_suspendida = false", Integer.class, id);
        if (dentro == null || dentro == 0) throw prohibido("Entra en la comunidad para usarla");
    }

    static ErrorUsuario noExiste() {
        return ErrorUsuario.noEncontrado("No existe o ya no está disponible");
    }

    private static ErrorUsuario prohibido(String mensaje) {
        return new ErrorUsuario(HttpStatus.FORBIDDEN, mensaje);
    }
}
