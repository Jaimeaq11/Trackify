package com.jaime.trackifybackend.comunidad;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quita lo de la comunidad antes de borrar una ruta o una cuenta. Va aparte y sin depender de los demás servicios
 * porque lo usan los borrados de siempre. Las denuncias no se borran: sirven para moderar.
 */
@Component
public class BorradosComunidad {

    private final JdbcTemplate jdbc;

    public BorradosComunidad(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** La publicación de esa ruta, si la tiene, con sus "me gusta". */
    @Transactional
    public void deRuta(Long rutaId, Long usuarioId) {
        jdbc.update("delete from me_gusta where publicacion_id in (select id from publicacion where ruta_id = ?)", rutaId);
        jdbc.update("delete from publicacion where ruta_id = ?", rutaId);
        olvidarSitiosBorrados(usuarioId);
    }

    /** Los sitios quitados se guardan solo mientras protejan algo publicado. */
    @Transactional
    public void olvidarSitiosBorrados(Long usuarioId) {
        jdbc.update("delete from sitio_oculto where usuario_id = ? and borrado = true "
                + "and not exists (select 1 from publicacion where autor_id = ?)", usuarioId, usuarioId);
    }

    /** Al salir de la comunidad. Los bloqueos se quedan: si no, saliendo y volviendo a entrar se los saltaría. */
    @Transactional
    public void alSalir(Long usuarioId) {
        jdbc.update("delete from me_gusta where usuario_id = ? or publicacion_id in (select id from publicacion where autor_id = ?)", usuarioId, usuarioId);
        jdbc.update("delete from publicacion where autor_id = ?", usuarioId);
        jdbc.update("delete from sitio_oculto where usuario_id = ?", usuarioId);
        jdbc.update("delete from seguimiento where seguidor_id = ? or seguido_id = ?", usuarioId, usuarioId);
    }

    @Transactional
    public void alEliminarCuenta(Long usuarioId) {
        alSalir(usuarioId);
        jdbc.update("delete from bloqueo where bloqueador_id = ? or bloqueado_id = ?", usuarioId, usuarioId);
        jdbc.update("update denuncia set denunciante_id = null where denunciante_id = ?", usuarioId);
    }
}
