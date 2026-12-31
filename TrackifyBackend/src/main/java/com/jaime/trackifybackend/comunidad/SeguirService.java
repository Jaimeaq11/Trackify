package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.Respuestas.Motero;
import com.jaime.trackifybackend.comunidad.Respuestas.Perfil;
import com.jaime.trackifybackend.comunidad.Respuestas.Relacion;
import com.jaime.trackifybackend.comunidad.modelos.Bloqueo;
import com.jaime.trackifybackend.comunidad.modelos.Seguimiento;
import com.jaime.trackifybackend.comunidad.modelos.Seguimiento.Estado;
import com.jaime.trackifybackend.comunidad.repositorios.BloqueoRepository;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.comunidad.repositorios.SeguimientoRepository;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Seguir, solicitudes, bloqueos, buscador y perfiles. Repetir una acción no falla ni duplica. */
@Service
public class SeguirService {

    private static final int MAX_RESULTADOS = 20;

    private final Acceso acceso;
    private final SeguimientoRepository seguimientos;
    private final BloqueoRepository bloqueos;
    private final PublicacionRepository publicaciones;
    private final ISubirArchivosService almacen;
    private final JdbcTemplate jdbc;

    public SeguirService(Acceso acceso, SeguimientoRepository seguimientos, BloqueoRepository bloqueos,
                         PublicacionRepository publicaciones, ISubirArchivosService almacen, JdbcTemplate jdbc) {
        this.acceso = acceso;
        this.seguimientos = seguimientos;
        this.bloqueos = bloqueos;
        this.publicaciones = publicaciones;
        this.almacen = almacen;
        this.jdbc = jdbc;
    }

    // ---------- Perfiles y listas ----------

    public Perfil perfil(Usuario mira, String nombreUsuario) {
        Usuario u = acceso.visible(mira, nombreUsuario);
        return new Perfil(u.getNombreUsuario(), u.getNombre(), foto(u), u.getPais(), u.getBiografia(),
                publicaciones.countByAutorId(u.getId()), Math.round(publicaciones.km(u.getId())),
                seguimientos.contarSeguidores(u.getId(), Estado.ACEPTADO), seguimientos.contarSeguidos(u.getId()),
                u.isCuentaPublica(), relaciones(mira, List.of(u)).get(u.getId()), acceso.puedeVerPublicaciones(mira, u));
    }

    public List<Motero> buscar(Usuario mira, String escrito) {
        String texto = escrito.trim().toLowerCase(Locale.ROOT);
        if (texto.startsWith("@")) texto = texto.substring(1);
        if (texto.length() < 2) return List.of();
        String sinComodines = texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return moteros(mira, seguimientos.buscar(sinComodines, mira.getId(), Limit.of(MAX_RESULTADOS)));
    }

    public List<Motero> seguidores(Usuario mira, String nombreUsuario) {
        return moteros(mira, seguimientos.seguidores(acceso.conAcceso(mira, nombreUsuario).getId(), Estado.ACEPTADO, mira.getId()));
    }

    public List<Motero> seguidos(Usuario mira, String nombreUsuario) {
        return moteros(mira, seguimientos.seguidos(acceso.conAcceso(mira, nombreUsuario).getId(), mira.getId()));
    }

    public List<Motero> solicitudes(Usuario yo) {
        return moteros(yo, seguimientos.seguidores(yo.getId(), Estado.PENDIENTE, yo.getId()));
    }

    public List<Motero> bloqueados(Usuario yo) {
        return moteros(yo, bloqueos.bloqueadosPor(yo.getId()));
    }

    // ---------- Seguir ----------

    /** A una cuenta pública se la sigue al momento; en una privada queda pedido. */
    @Transactional
    public void seguir(Usuario yo, String nombreUsuario) {
        Long id = otro(yo, nombreUsuario, "No puedes seguirte a ti mismo").getId();
        acceso.reservar(yo.getId(), id);
        // Tras reservar se mira otra vez: pueden haberse bloqueado o cambiado la privacidad mientras tanto
        if (hayBloqueo(yo.getId(), id)) throw Acceso.noExiste();
        if (seguimientos.findBySeguidorIdAndSeguidoId(yo.getId(), id).isPresent()) return;
        jdbc.update("insert into seguimiento (seguidor_id, seguido_id, estado, fecha) "
                + "select ?, id, case when cuenta_publica then 'ACEPTADO' else 'PENDIENTE' end, current_timestamp "
                + "from usuarios where id = ? and comunidad_desde is not null", yo.getId(), id);
    }

    /** También cancela una solicitud. */
    @Transactional
    public void dejarDeSeguir(Usuario yo, String nombreUsuario) {
        quitar(yo.getId(), acceso.visible(yo, nombreUsuario).getId());
    }

    @Transactional
    public void quitarSeguidor(Usuario yo, String nombreUsuario) {
        quitar(acceso.visible(yo, nombreUsuario).getId(), yo.getId());
    }

    @Transactional
    public void aceptar(Usuario yo, String nombreUsuario) {
        Usuario quien = acceso.visible(yo, nombreUsuario);
        seguimientos.findBySeguidorIdAndSeguidoId(quien.getId(), yo.getId())
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Esa solicitud ya no está"))
                .setEstado(Estado.ACEPTADO);
    }

    /** No se avisa a quien lo pidió. Si ya era seguidor, no le echa. */
    @Transactional
    public void rechazar(Usuario yo, String nombreUsuario) {
        jdbc.update("delete from seguimiento where seguidor_id = ? and seguido_id = ? and estado = 'PENDIENTE'",
                acceso.visible(yo, nombreUsuario).getId(), yo.getId());
    }

    private void quitar(Long seguidor, Long seguido) {
        jdbc.update("delete from seguimiento where seguidor_id = ? and seguido_id = ?", seguidor, seguido);
    }

    // ---------- Bloquear ----------

    /** Se dejan de seguir y se borran los "me gusta" entre los dos. No se avisa. */
    @Transactional
    public void bloquear(Usuario yo, String nombreUsuario) {
        Usuario quien = acceso.porNombre(nombreUsuario);
        // Se mira tras reservar: a quien ya he bloqueado no le veo, y un doble toque acabaría en "no existe"
        acceso.reservar(yo.getId(), quien.getId());
        if (bloqueos.existsByBloqueadorIdAndBloqueadoId(yo.getId(), quien.getId())) return;
        otro(yo, nombreUsuario, "No puedes bloquearte a ti mismo");

        Bloqueo b = new Bloqueo();
        b.setBloqueador(yo);
        b.setBloqueado(quien);
        bloqueos.saveAndFlush(b);
        quitar(yo.getId(), quien.getId());
        quitar(quien.getId(), yo.getId());
        quitarMeGusta(yo.getId(), quien.getId());
        quitarMeGusta(quien.getId(), yo.getId());
    }

    @Transactional
    public void desbloquear(Usuario yo, String nombreUsuario) {
        jdbc.update("delete from bloqueo where bloqueador_id = ? and bloqueado_id = ?", yo.getId(), acceso.porNombre(nombreUsuario).getId());
    }

    private void quitarMeGusta(Long de, Long autor) {
        jdbc.update("delete from me_gusta where usuario_id = ? and publicacion_id in (select id from publicacion where autor_id = ?)", de, autor);
    }

    private boolean hayBloqueo(Long a, Long b) {
        return bloqueos.existsByBloqueadorIdAndBloqueadoId(a, b) || bloqueos.existsByBloqueadorIdAndBloqueadoId(b, a);
    }

    private Usuario otro(Usuario yo, String nombreUsuario, String siSoyYo) {
        Usuario quien = acceso.visible(yo, nombreUsuario);
        if (quien.getId().equals(yo.getId())) throw ErrorUsuario.datos(siSoyYo);
        return quien;
    }

    // ---------- Cómo se enseña a la gente ----------

    List<Motero> moteros(Usuario mira, List<Usuario> gente) {
        Map<Long, Relacion> relaciones = relaciones(mira, gente);
        return gente.stream()
                .map(u -> new Motero(u.getNombreUsuario(), u.getNombre(), foto(u), relaciones.get(u.getId())))
                .toList();
    }

    /** Una sola consulta para todos. */
    private Map<Long, Relacion> relaciones(Usuario mira, Collection<Usuario> gente) {
        List<Long> ids = gente.stream().map(Usuario::getId).distinct().toList();
        Map<Long, Estado> sigo = seguimientos.findBySeguidorIdAndSeguidoIdIn(mira.getId(), ids).stream()
                .collect(Collectors.toMap(s -> s.getSeguido().getId(), Seguimiento::getEstado));
        return ids.stream().collect(Collectors.toMap(id -> id, id -> {
            if (id.equals(mira.getId())) return Relacion.YO;
            Estado estado = sigo.get(id);
            if (estado == null) return Relacion.NINGUNA;
            return estado == Estado.ACEPTADO ? Relacion.SIGUIENDO : Relacion.SOLICITADO;
        }));
    }

    /**
     * Solo fotos de nuestro almacén o de Google. La app deja guardar cualquier enlace https, y uno a un servidor
     * ajeno le diría a su dueño la IP de quien mire el perfil.
     */
    private String foto(Usuario u) {
        String url = u.getFotoURL();
        if (url == null || url.isBlank()) return null;
        return almacen.esNuestra(url) || esDeGoogle(url) ? url : null;
    }

    private static boolean esDeGoogle(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && uri.getHost() != null && uri.getHost().endsWith(".googleusercontent.com");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
