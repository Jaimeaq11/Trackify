package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.modelos.Denuncia;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia.Estado;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia.Motivo;
import com.jaime.trackifybackend.comunidad.modelos.Publicacion;
import com.jaime.trackifybackend.comunidad.repositorios.DenunciaRepository;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.CorreoService;
import com.jaime.trackifybackend.services.ErrorUsuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Denunciar y moderar. Nada se retira solo: siempre lo decide un admin. */
@Service
public class DenunciaService {

    private static final Logger log = LoggerFactory.getLogger(DenunciaService.class);

    private final Acceso acceso;
    private final DenunciaRepository denuncias;
    private final PublicacionRepository publicaciones;
    private final UsuarioRepository usuarios;
    private final BorradosComunidad borrados;
    private final CorreoService correo;
    private final String urlPublica;

    public DenunciaService(Acceso acceso, DenunciaRepository denuncias, PublicacionRepository publicaciones, UsuarioRepository usuarios,
                           BorradosComunidad borrados, CorreoService correo, @Value("${app.url-publica}") String urlPublica) {
        this.acceso = acceso;
        this.denuncias = denuncias;
        this.publicaciones = publicaciones;
        this.usuarios = usuarios;
        this.borrados = borrados;
        this.correo = correo;
        this.urlPublica = urlPublica;
    }

    /** Una publicación o una cuenta, solo una de las dos. Repetirla no crea otra. */
    public void denunciar(Usuario yo, Long publicacionId, String nombreUsuario, Motivo motivo, String comentario) {
        if (motivo == null) throw ErrorUsuario.datos("Elige un motivo");
        if ((publicacionId == null) == (nombreUsuario == null)) throw ErrorUsuario.datos("Di qué quieres denunciar");
        String limpio = comentario == null || comentario.isBlank() ? null : comentario.trim();
        if (limpio != null && limpio.length() > 500) throw ErrorUsuario.datos("El comentario no puede pasar de 500 caracteres");
        // A quien ya la denunció le ha desaparecido: se mira antes, para que repetirla no dé error
        if (publicacionId != null && denuncias.existsByDenuncianteIdAndPublicacionId(yo.getId(), publicacionId)) return;

        Publicacion p = publicacionId == null ? null : acceso.publicacionVisible(yo, publicacionId);
        Usuario denunciado = p == null ? acceso.visible(yo, nombreUsuario) : p.getAutor();
        if (denunciado.getId().equals(yo.getId())) throw ErrorUsuario.datos("No puedes denunciarte a ti mismo");
        if (p == null && denuncias.existsByDenuncianteIdAndDenunciadoIdAndPublicacionIdIsNullAndEstado(
                yo.getId(), denunciado.getId(), Estado.PENDIENTE)) return;

        Denuncia d = new Denuncia();
        d.setDenuncianteId(yo.getId());
        d.setDenunciadoId(denunciado.getId());
        d.setPublicacionId(publicacionId);
        d.setNombreDenunciado(denunciado.getNombreUsuario());
        d.setTexto(p == null ? texto(denunciado.getNombre(), denunciado.getBiografia()) : texto(p.getRuta()));
        d.setMotivo(motivo);
        d.setComentario(limpio);
        denuncias.save(d);
        avisar(motivo);
    }

    private static String texto(Ruta ruta) {
        return texto(ruta.getNombre(), ruta.getDescripcion());
    }

    private static String texto(String titulo, String detalle) {
        return (titulo == null ? "" : titulo) + (detalle == null || detalle.isBlank() ? "" : "\n" + detalle);
    }

    /** La denuncia ya está guardada: si falla el correo, se verá en el panel. */
    private void avisar(Motivo motivo) {
        for (Usuario admin : usuarios.findByRolIgnoreCase("admin")) {
            try {
                correo.enviarDenuncia(admin.getEmail(), motivo.texto, urlPublica + "/admin/denuncias");
            } catch (RuntimeException e) {
                log.error("No se pudo avisar de una denuncia: {}", e.getMessage());
            }
        }
    }

    // ---------- Moderar ----------

    public List<Denuncia> pendientes() {
        return denuncias.findByEstadoOrderByIdDesc(Estado.PENDIENTE);
    }

    /** Quita la publicación y resuelve todas sus denuncias. */
    @Transactional
    public void retirar(Long id) {
        Denuncia d = pendiente(id);
        if (d.getPublicacionId() == null) throw ErrorUsuario.datos("Esta denuncia es de una cuenta, no de una publicación");
        publicaciones.findById(d.getPublicacionId()).ifPresent(p -> borrados.deRuta(p.getRuta().getId(), p.getAutor().getId()));
        resolver(denuncias.findByEstadoAndPublicacionId(Estado.PENDIENTE, d.getPublicacionId()), Estado.RETIRADA);
    }

    /** Deja a la persona fuera de la comunidad, sin tocar su cuenta ni sus rutas. */
    @Transactional
    public void suspender(Long id) {
        Denuncia d = pendiente(id);
        if (usuarios.cambiarSuspension(d.getDenunciadoId(), true) == 0) throw ErrorUsuario.noEncontrado("Esa cuenta ya no existe");
        resolver(denuncias.findByEstadoAndDenunciadoId(Estado.PENDIENTE, d.getDenunciadoId()), Estado.SUSPENDIDA);
    }

    @Transactional
    public void desestimar(Long id) {
        resolver(List.of(pendiente(id)), Estado.DESESTIMADA);
    }

    @Transactional
    public void readmitir(Usuario u) {
        usuarios.cambiarSuspension(u.getId(), false);
    }

    private Denuncia pendiente(Long id) {
        return denuncias.findById(id).filter(d -> d.getEstado() == Estado.PENDIENTE)
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Esa denuncia ya está resuelta"));
    }

    private static void resolver(List<Denuncia> lista, Estado estado) {
        lista.forEach(d -> d.setEstado(estado));
    }
}
