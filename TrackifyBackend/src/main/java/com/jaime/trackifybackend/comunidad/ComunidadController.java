package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.Respuestas.*;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia.Motivo;
import com.jaime.trackifybackend.services.ErrorUsuario;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** La comunidad para la app. Aquí no hay lógica: cada llamada empieza por {@link Acceso}. */
@RestController
@RequestMapping("/api/comunidad")
public class ComunidadController {

    /** Sin "publica", la cuenta nace privada. */
    public record Entrada(String nombreUsuario, Boolean mayorDe16, Integer normas, Boolean publica) {
    }

    public record NombreUsuario(String nombreUsuario) {
    }

    public record Privacidad(Boolean publica) {
    }

    public record NuevaVisibilidad(Boolean publicar, Boolean ensenarInclinacion) {
    }

    public record Normas(Integer normas) {
    }

    public record DatosSitio(String nombre, Double latitud, Double longitud, Integer distanciaM) {
    }

    public record Publicar(Boolean ensenarInclinacion) {
    }

    public record NuevaDenuncia(Long publicacionId, String nombreUsuario, Motivo motivo, String comentario) {
    }

    private final Acceso acceso;
    private final MiembroService miembros;
    private final SitiosOcultosService sitios;
    private final SeguirService seguir;
    private final PublicacionService publicaciones;
    private final DenunciaService denuncias;

    public ComunidadController(Acceso acceso, MiembroService miembros, SitiosOcultosService sitios, SeguirService seguir,
                               PublicacionService publicaciones, DenunciaService denuncias) {
        this.acceso = acceso;
        this.miembros = miembros;
        this.sitios = sitios;
        this.seguir = seguir;
        this.publicaciones = publicaciones;
        this.denuncias = denuncias;
    }

    // ---------- Yo en la comunidad ----------

    @GetMapping
    public Estado estado(Authentication auth) {
        return miembros.estado(acceso.usuario(auth));
    }

    @PostMapping("/entrar")
    public Estado entrar(@RequestBody Entrada e, Authentication auth) {
        return miembros.entrar(acceso.usuario(auth), e.nombreUsuario(), Boolean.TRUE.equals(e.mayorDe16()), e.normas(),
                Boolean.TRUE.equals(e.publica()));
    }

    /** Se pregunta mientras se escribe, también antes de entrar. */
    @GetMapping("/nombre-libre")
    public NombreLibre nombreLibre(@RequestParam String nombre, Authentication auth) {
        return miembros.nombreLibre(acceso.usuario(auth), nombre);
    }

    @DeleteMapping("/salir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void salir(Authentication auth) {
        miembros.salir(acceso.usuario(auth));
    }

    @PutMapping("/nombre-usuario")
    public Estado cambiarNombre(@RequestBody NombreUsuario n, Authentication auth) {
        return miembros.cambiarNombre(acceso.miembro(auth), n.nombreUsuario());
    }

    @PutMapping("/privacidad")
    public Estado cambiarPrivacidad(@RequestBody Privacidad p, Authentication auth) {
        if (p.publica() == null) throw ErrorUsuario.datos("Falta decir si la cuenta es pública");
        return miembros.cambiarPrivacidad(acceso.miembro(auth), p.publica());
    }

    /** Sin pedir ser miembro, como dejarDePublicar: pasar a "Solo yo" se puede siempre. */
    @PutMapping("/visibilidad")
    public Estado cambiarVisibilidad(@RequestBody NuevaVisibilidad v, Authentication auth) {
        if (v.publicar() == null || v.ensenarInclinacion() == null) throw ErrorUsuario.datos("Falta decir quién ve las rutas nuevas");
        return miembros.cambiarVisibilidad(acceso.usuario(auth), v.publicar(), v.ensenarInclinacion());
    }

    @PutMapping("/normas")
    public Estado aceptarNormas(@RequestBody Normas n, Authentication auth) {
        return miembros.aceptarNormas(acceso.dentro(auth), n.normas());
    }

    // ---------- Sitios ocultos ----------

    @GetMapping("/sitios-ocultos")
    public List<Sitio> sitios(Authentication auth) {
        return sitios.listar(acceso.miembro(auth));
    }

    @PostMapping("/sitios-ocultos")
    public Sitio crearSitio(@RequestBody DatosSitio s, Authentication auth) {
        return sitios.crear(acceso.miembro(auth), s.nombre(), s.latitud(), s.longitud(), s.distanciaM());
    }

    /** Si se mueve de sitio, vuelve con otro id. */
    @PutMapping("/sitios-ocultos/{id}")
    public Sitio editarSitio(@PathVariable Long id, @RequestBody DatosSitio s, Authentication auth) {
        return sitios.editar(acceso.miembro(auth), id, s.nombre(), s.latitud(), s.longitud(), s.distanciaM());
    }

    @DeleteMapping("/sitios-ocultos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarSitio(@PathVariable Long id, Authentication auth) {
        sitios.borrar(acceso.miembro(auth), id);
    }

    // ---------- Publicaciones ----------

    @GetMapping("/feed")
    public Pagina feed(@RequestParam(required = false) Long antesDe, Authentication auth) {
        return publicaciones.feed(acceso.miembro(auth), antesDe);
    }

    @GetMapping("/publicaciones/{id}")
    public PublicacionVista publicacion(@PathVariable Long id, Authentication auth) {
        return publicaciones.ver(acceso.miembro(auth), id);
    }

    /** Sin pedir ser miembro, como dejarDePublicar: para esconder una hay que poder ver que está publicada. */
    @GetMapping("/rutas/{id}/publicacion")
    public Publicada estaPublicada(@PathVariable Long id, Authentication auth) {
        return publicaciones.estaPublicada(acceso.usuario(auth), id);
    }

    @PutMapping("/rutas/{id}/publicacion")
    public PublicacionVista publicar(@PathVariable Long id, @RequestBody Publicar p, Authentication auth) {
        return publicaciones.publicar(acceso.miembro(auth), id, p.ensenarInclinacion());
    }

    /** Sin pedir ser miembro: esconder lo suyo se puede siempre. */
    @DeleteMapping("/rutas/{id}/publicacion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dejarDePublicar(@PathVariable Long id, Authentication auth) {
        publicaciones.dejarDePublicar(acceso.usuario(auth), id);
    }

    @GetMapping("/publicaciones/{id}/me-gusta")
    public List<Motero> quienesDieronMeGusta(@PathVariable Long id, Authentication auth) {
        return publicaciones.quienesDieronMeGusta(acceso.miembro(auth), id);
    }

    @PutMapping("/publicaciones/{id}/me-gusta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void meGusta(@PathVariable Long id, Authentication auth) {
        publicaciones.meGusta(acceso.miembro(auth), id);
    }

    @DeleteMapping("/publicaciones/{id}/me-gusta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarMeGusta(@PathVariable Long id, Authentication auth) {
        publicaciones.quitarMeGusta(acceso.miembro(auth), id);
    }

    // ---------- Gente ----------

    @GetMapping("/usuarios")
    public List<Motero> buscar(@RequestParam(defaultValue = "") String buscar, Authentication auth) {
        return seguir.buscar(acceso.miembro(auth), buscar);
    }

    @GetMapping("/usuarios/{nombre}")
    public Perfil perfil(@PathVariable String nombre, Authentication auth) {
        return seguir.perfil(acceso.miembro(auth), nombre);
    }

    @GetMapping("/usuarios/{nombre}/publicaciones")
    public Pagina publicacionesDe(@PathVariable String nombre, @RequestParam(required = false) Long antesDe, Authentication auth) {
        return publicaciones.deUsuario(acceso.miembro(auth), nombre, antesDe);
    }

    @GetMapping("/usuarios/{nombre}/seguidores")
    public List<Motero> seguidores(@PathVariable String nombre, Authentication auth) {
        return seguir.seguidores(acceso.miembro(auth), nombre);
    }

    @GetMapping("/usuarios/{nombre}/seguidos")
    public List<Motero> seguidos(@PathVariable String nombre, Authentication auth) {
        return seguir.seguidos(acceso.miembro(auth), nombre);
    }

    @PutMapping("/usuarios/{nombre}/seguir")
    public Perfil seguir(@PathVariable String nombre, Authentication auth) {
        var yo = acceso.miembro(auth);
        seguir.seguir(yo, nombre);
        return seguir.perfil(yo, nombre);
    }

    @DeleteMapping("/usuarios/{nombre}/seguir")
    public Perfil dejarDeSeguir(@PathVariable String nombre, Authentication auth) {
        var yo = acceso.miembro(auth);
        seguir.dejarDeSeguir(yo, nombre);
        return seguir.perfil(yo, nombre);
    }

    @DeleteMapping("/seguidores/{nombre}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarSeguidor(@PathVariable String nombre, Authentication auth) {
        seguir.quitarSeguidor(acceso.miembro(auth), nombre);
    }

    @GetMapping("/solicitudes")
    public List<Motero> solicitudes(Authentication auth) {
        return seguir.solicitudes(acceso.miembro(auth));
    }

    @PutMapping("/solicitudes/{nombre}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void aceptar(@PathVariable String nombre, Authentication auth) {
        seguir.aceptar(acceso.miembro(auth), nombre);
    }

    @DeleteMapping("/solicitudes/{nombre}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rechazar(@PathVariable String nombre, Authentication auth) {
        seguir.rechazar(acceso.miembro(auth), nombre);
    }

    @GetMapping("/bloqueados")
    public List<Motero> bloqueados(Authentication auth) {
        return seguir.bloqueados(acceso.miembro(auth));
    }

    @PutMapping("/usuarios/{nombre}/bloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void bloquear(@PathVariable String nombre, Authentication auth) {
        seguir.bloquear(acceso.miembro(auth), nombre);
    }

    @DeleteMapping("/usuarios/{nombre}/bloquear")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desbloquear(@PathVariable String nombre, Authentication auth) {
        seguir.desbloquear(acceso.miembro(auth), nombre);
    }

    @PostMapping("/denuncias")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void denunciar(@RequestBody NuevaDenuncia d, Authentication auth) {
        denuncias.denunciar(acceso.miembro(auth), d.publicacionId(), d.nombreUsuario(), d.motivo(), d.comentario());
    }
}
