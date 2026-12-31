package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.comunidad.Respuestas.*;
import com.jaime.trackifybackend.comunidad.modelos.Publicacion;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository.Cuenta;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository.FotoDeRuta;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository.MotoDeRuta;
import com.jaime.trackifybackend.comunidad.repositorios.SeguimientoRepository;
import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import com.jaime.trackifybackend.services.LimpiaFotos;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/** Publicar rutas, el feed y los "me gusta". */
@Service
public class PublicacionService {

    private static final int POR_PAGINA = 20;

    private final Acceso acceso;
    private final SeguirService seguir;
    private final Recorridos recorridos;
    private final BorradosComunidad borrados;
    private final PublicacionRepository publicaciones;
    private final SeguimientoRepository seguimientos;
    private final RutaRepository rutas;
    private final FotoRutaRepository fotos;
    private final ISubirArchivosService almacen;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaccion;

    PublicacionService(Acceso acceso, SeguirService seguir, Recorridos recorridos, BorradosComunidad borrados,
                       PublicacionRepository publicaciones, SeguimientoRepository seguimientos, RutaRepository rutas,
                       FotoRutaRepository fotos, ISubirArchivosService almacen, JdbcTemplate jdbc, TransactionTemplate transaccion) {
        this.acceso = acceso;
        this.seguir = seguir;
        this.recorridos = recorridos;
        this.borrados = borrados;
        this.publicaciones = publicaciones;
        this.seguimientos = seguimientos;
        this.rutas = rutas;
        this.fotos = fotos;
        this.almacen = almacen;
        this.jdbc = jdbc;
        this.transaccion = transaccion;
    }

    // ---------- Publicar ----------

    /** Cómo la verán los demás, hecha con lo mismo que luego se publica. */
    public VistaPrevia vistaPrevia(Usuario yo, Long rutaId) {
        Ruta ruta = mia(yo, rutaId);
        Optional<Publicacion> publicada = publicaciones.findByRuta(ruta);
        List<Punto> puntos = recorridos.puntos(rutaId);
        List<Zona> zonas = recorridos.zonasParaPublicar(yo.getId());

        Publicacion p = new Publicacion();
        p.setRuta(ruta);
        p.setAutor(yo);
        p.setEnsenarInclinacion(true);
        p.setTrazada(publicada.map(Publicacion::getTrazada).orElseGet(() -> RecorteRuta.de(puntos, zonas)));
        return new VistaPrevia(vistas(yo, List.of(p)).getFirst(), publicada.isPresent(), !zonas.isEmpty(), RecorteRuta.ocultaAlgo(puntos, zonas));
    }

    public Publicada estaPublicada(Usuario yo, Long rutaId) {
        return new Publicada(publicaciones.findByRuta(mia(yo, rutaId)).isPresent());
    }

    /** Si ya lo estaba, solo cambia si se enseña la inclinación: ni el mapa ni su sitio en el feed. */
    public PublicacionVista publicar(Usuario yo, Long rutaId, Boolean ensenarInclinacion) {
        if (ensenarInclinacion == null) throw ErrorUsuario.datos("Falta decir si se enseña la inclinación");
        Ruta ruta = mia(yo, rutaId);
        limpiarFotos(ruta); // descarga y sube fotos: fuera de la transacción, que puede tardar
        Publicacion publicada = transaccion.execute(t -> {
            acceso.reservar(yo.getId());
            Publicacion p = publicaciones.findByRuta(ruta).orElseGet(() -> {
                Publicacion nueva = new Publicacion();
                nueva.setRuta(ruta);
                nueva.setAutor(yo);
                nueva.setTrazada(RecorteRuta.de(recorridos.puntos(rutaId), recorridos.zonasParaPublicar(yo.getId())));
                return nueva;
            });
            p.setEnsenarInclinacion(ensenarInclinacion);
            return publicaciones.saveAndFlush(p);
        });
        return vistas(yo, List.of(publicada)).getFirst();
    }

    @Transactional
    public void dejarDePublicar(Usuario yo, Long rutaId) {
        borrados.deRuta(mia(yo, rutaId).getId(), yo.getId());
    }

    private Ruta mia(Usuario yo, Long rutaId) {
        return rutas.findByIdAndUsuario(rutaId, yo).orElseThrow(() -> ErrorUsuario.noEncontrado("Ruta no encontrada"));
    }

    /** Las fotos subidas antes de que el servidor las limpiara pueden llevar la ubicación. */
    private void limpiarFotos(Ruta ruta) {
        List<FotoRuta> todas = fotos.findByRutaOrderByIdAsc(ruta);
        for (int i = 0; i < todas.size(); i++) {
            FotoRuta foto = todas.get(i);
            if (foto.isLimpia()) continue;
            try {
                limpiar(foto);
            } catch (IOException | ErrorUsuario e) {
                throw ErrorUsuario.datos("La foto " + (i + 1) + " no se puede preparar. Quítala e inténtalo de nuevo.");
            }
        }
    }

    private void limpiar(FotoRuta foto) throws IOException {
        String vieja = foto.getUrl();
        byte[] original = almacen.descargar(vieja);
        byte[] limpia = LimpiaFotos.limpiar(original);
        if (Arrays.equals(original, limpia)) {
            fotos.cambiarPorLimpia(foto.getId(), vieja, vieja);
            return;
        }
        String nueva = almacen.subir(limpia, LimpiaFotos.tipo(limpia), "rutas");
        // Si mientras tanto la ha borrado su dueño, sobra la que se acaba de subir
        boolean cambiada = fotos.cambiarPorLimpia(foto.getId(), vieja, nueva) > 0;
        almacen.borrar(cambiada ? vieja : nueva);
    }

    // ---------- Ver ----------

    public PublicacionVista ver(Usuario mira, Long id) {
        return vistas(mira, List.of(acceso.publicacionVisible(mira, id))).getFirst();
    }

    public Pagina feed(Usuario mira, Long antesDe) {
        return pagina(mira, publicaciones.feed(mira.getId(), desde(antesDe), Limit.of(POR_PAGINA + 1)));
    }

    public Pagina deUsuario(Usuario mira, String nombreUsuario, Long antesDe) {
        Usuario autor = acceso.conAcceso(mira, nombreUsuario);
        return pagina(mira, publicaciones.deAutor(autor.getId(), mira.getId(), desde(antesDe), Limit.of(POR_PAGINA + 1)));
    }

    private static long desde(Long antesDe) {
        return antesDe == null ? Long.MAX_VALUE : antesDe;
    }

    /** Se pide una de más para saber si hay otra página. */
    private Pagina pagina(Usuario mira, List<Publicacion> lista) {
        boolean hayMas = lista.size() > POR_PAGINA;
        List<Publicacion> estas = hayMas ? lista.subList(0, POR_PAGINA) : lista;
        return new Pagina(vistas(mira, estas), hayMas ? estas.getLast().getId() : null);
    }

    /** El único sitio donde una ruta se convierte en lo que ven los demás. Las mismas consultas para una que para veinte. */
    private List<PublicacionVista> vistas(Usuario mira, List<Publicacion> lista) {
        if (lista.isEmpty()) return List.of();
        List<Long> ids = lista.stream().map(Publicacion::getId).filter(Objects::nonNull).toList();
        List<Long> idsRutas = lista.stream().map(p -> p.getRuta().getId()).toList();
        List<Motero> autores = seguir.moteros(mira, lista.stream().map(Publicacion::getAutor).toList());
        Map<Long, String> motos = publicaciones.motos(idsRutas).stream()
                .collect(Collectors.toMap(MotoDeRuta::rutaId, m -> (m.marca() + " " + m.modelo()).trim()));
        Map<Long, List<FotoPublica>> susFotos = publicaciones.fotos(idsRutas).stream()
                .collect(Collectors.groupingBy(FotoDeRuta::rutaId, Collectors.mapping(f -> new FotoPublica(f.url(), f.miniatura()), Collectors.toList())));
        Map<Long, Long> meGusta = publicaciones.meGusta(ids).stream().collect(Collectors.toMap(Cuenta::id, Cuenta::total));
        Set<Long> meGustanAMi = new HashSet<>(publicaciones.meGustanA(mira.getId(), ids));

        List<PublicacionVista> vistas = new ArrayList<>();
        for (int i = 0; i < lista.size(); i++) {
            Publicacion p = lista.get(i);
            Ruta r = p.getRuta();
            vistas.add(new PublicacionVista(p.getId(), autores.get(i), r.getNombre(), r.getDescripcion(), r.getFecha(),
                    Math.round(r.getDistanciaKm()), motos.get(r.getId()),
                    inclinacion(p, r.getInclinacionMaxIzquierda()), inclinacion(p, r.getInclinacionMaxDerecha()),
                    p.getTrazada(), susFotos.getOrDefault(r.getId(), List.of()),
                    p.getId() == null ? 0 : meGusta.getOrDefault(p.getId(), 0L), p.getId() != null && meGustanAMi.contains(p.getId())));
        }
        return vistas;
    }

    private static Double inclinacion(Publicacion p, double grados) {
        return p.isEnsenarInclinacion() && grados > 0 ? grados : null;
    }

    // ---------- Me gusta ----------

    public void meGusta(Usuario yo, Long id) {
        Long publicacion = acceso.publicacionVisible(yo, id).getId();
        try {
            jdbc.update("insert into me_gusta (publicacion_id, usuario_id) values (?, ?) on conflict do nothing", publicacion, yo.getId());
        } catch (DataIntegrityViolationException e) {
            throw Acceso.noExiste(); // la han quitado justo ahora
        }
    }

    public void quitarMeGusta(Usuario yo, Long id) {
        jdbc.update("delete from me_gusta where publicacion_id = ? and usuario_id = ?", acceso.publicacionVisible(yo, id).getId(), yo.getId());
    }

    /** Solo lo sabe el autor. */
    public List<Motero> quienesDieronMeGusta(Usuario yo, Long id) {
        Publicacion p = acceso.publicacionVisible(yo, id);
        if (!p.getAutor().getId().equals(yo.getId())) throw Acceso.noExiste();
        return seguir.moteros(yo, seguimientos.aQuienGusta(id, yo.getId()));
    }
}
