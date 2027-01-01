package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.Estadisticas;
import com.jaime.trackifybackend.DTO.KmMes;
import java.time.LocalDate;
import com.jaime.trackifybackend.models.Datos;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.DatosRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.repositories.MotoRepository;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.MotoService;
import com.jaime.trackifybackend.services.RutaService;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/** Panel, historial de rutas, detalle de cada ruta y mapa general (web, con sesión). */
@Controller
public class RutasController {

    /** Máximo de puntos por ruta en el mapa general (para que no pese demasiado). */
    private static final int PUNTOS_MAX_MAPA_GENERAL = 400;

    private final DetallesUsuarioService usuarioService;
    private final RutaRepository rutaRepository;
    private final DatosRepository datosRepository;
    private final RutaService rutaService;
    private final MotoService motoService;
    private final MotoRepository motoRepository;

    public RutasController(DetallesUsuarioService usuarioService, RutaRepository rutaRepository,
                           DatosRepository datosRepository, RutaService rutaService,
                           MotoService motoService, MotoRepository motoRepository) {
        this.usuarioService = usuarioService;
        this.rutaRepository = rutaRepository;
        this.datosRepository = datosRepository;
        this.rutaService = rutaService;
        this.motoService = motoService;
        this.motoRepository = motoRepository;
    }

    // ---------- Panel ----------

    @GetMapping("/panel")
    public String panel(Authentication auth, Model model) {
        Usuario usuario = usuarioObligatorio(auth);
        if (!usuario.isOnboardingCompletado()) {
            return "redirect:/bienvenida";
        }
        List<Ruta> rutas = rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(usuario);
        model.addAttribute("stats", Estadisticas.de(rutas));
        model.addAttribute("conMoto", deVariasMotos(rutas));
        model.addAttribute("recientes", rutas.stream().limit(5).toList());
        model.addAttribute("kmPorMes", KmMes.desdeLaPrimera(rutas, LocalDate.now()));
        return "app/panel";
    }

    // ---------- Historial ----------

    @GetMapping("/rutas")
    public String rutas(Authentication auth, Model model) {
        Usuario usuario = usuarioObligatorio(auth);
        List<Ruta> rutas = rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(usuario);
        model.addAttribute("rutas", rutas);
        model.addAttribute("conMoto", deVariasMotos(rutas));
        model.addAttribute("stats", Estadisticas.de(rutas));
        model.addAttribute("motos", motoService.deUsuario(usuario));
        return "app/rutas";
    }

    /** Solo entonces hace falta decir con qué moto se hizo cada una. */
    private static boolean deVariasMotos(List<Ruta> rutas) {
        return rutas.stream().map(Ruta::getMotoId).filter(Objects::nonNull).distinct().count() > 1;
    }

    // ---------- Detalle ----------

    @GetMapping("/rutas/{id}")
    public String detalle(@PathVariable Long id, Authentication auth, Model model) {
        Ruta ruta = rutaDelUsuario(id, auth);
        model.addAttribute("ruta", ruta);
        model.addAttribute("fotos", rutaService.fotos(ruta));
        model.addAttribute("maxFotos", FotoRuta.MAX_POR_RUTA);
        model.addAttribute("motos", motoService.deUsuario(ruta.getUsuario()));
        return "app/ruta";
    }

    @PostMapping("/rutas/{id}/fotos")
    public String subirFoto(@PathVariable Long id, @RequestParam(required = false) MultipartFile foto,
                            Authentication auth, RedirectAttributes redirect) {
        Ruta ruta = rutaDelUsuario(id, auth);
        try {
            rutaService.anadirFoto(ruta, foto);
            redirect.addFlashAttribute("aviso", "Foto añadida");
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        } catch (IOException e) {
            redirect.addFlashAttribute("error", "No se pudo guardar la foto. Inténtalo de nuevo.");
        }
        return "redirect:/rutas/" + id + "#fotos";
    }

    @PostMapping("/rutas/{id}/fotos/{fotoId}/eliminar")
    public String borrarFoto(@PathVariable Long id, @PathVariable Long fotoId, Authentication auth, RedirectAttributes redirect) {
        Ruta ruta = rutaDelUsuario(id, auth);
        try {
            rutaService.borrarFoto(ruta, fotoId);
            redirect.addFlashAttribute("aviso", "Foto eliminada");
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/rutas/" + id + "#fotos";
    }

    /** Puntos de la trazada en formato compacto: [lat, lon, velocidad, inclinación, "hh:mm:ss", lado, corte]. Con corte, no se une al anterior. */
    @GetMapping("/rutas/{id}/trazada")
    @ResponseBody
    public List<Object[]> trazada(@PathVariable Long id, Authentication auth) {
        Ruta ruta = rutaDelUsuario(id, auth);
        List<Object[]> puntos = new ArrayList<>();
        Datos anterior = null; // null también tras un hueco sin GPS
        for (Datos d : datosRepository.findByRutaOrderByIdAsc(ruta)) {
            if (!Trazada.conGps(d.getLatitud(), d.getLongitud())) {
                anterior = null;
                continue;
            }
            boolean corte = !puntos.isEmpty() && (anterior == null || Trazada.haySalto(
                    anterior.getLatitud(), anterior.getLongitud(), d.getLatitud(), d.getLongitud()));
            anterior = d;
            puntos.add(new Object[]{
                    d.getLatitud(), d.getLongitud(), d.getVelocidad(), d.getInclinacion(),
                    d.getHora() == null ? "" : d.getHora().toString(), d.getLado(), corte
            });
        }
        return puntos;
    }

    @PostMapping("/rutas/{id}/editar")
    public String editar(@PathVariable Long id,
                         @RequestParam String nombre,
                         @RequestParam(required = false, defaultValue = "") String descripcion,
                         @RequestParam(required = false) Long motoId,
                         Authentication auth, RedirectAttributes redirect) {
        Ruta ruta = rutaDelUsuario(id, auth);
        String nombreLimpio = nombre.trim();
        String descripcionLimpia = descripcion.trim();

        if (nombreLimpio.isEmpty() || nombreLimpio.length() > 100) {
            redirect.addFlashAttribute("error", "El nombre es obligatorio (máximo 100 caracteres)");
        } else if (descripcionLimpia.length() > 255) {
            redirect.addFlashAttribute("error", "La descripción no puede pasar de 255 caracteres");
        } else {
            ruta.setNombre(nombreLimpio);
            ruta.setDescripcion(descripcionLimpia);
            // motoId vacío = sin moto; si no es suya se ignora
            ruta.setMoto(motoId == null ? null
                    : motoRepository.findByIdAndUsuario(motoId, ruta.getUsuario()).orElse(ruta.getMoto()));
            rutaRepository.save(ruta);
            redirect.addFlashAttribute("aviso", "Ruta actualizada");
        }
        return "redirect:/rutas/" + id;
    }

    @PostMapping("/rutas/{id}/eliminar")
    public String eliminar(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        Ruta ruta = rutaDelUsuario(id, auth);
        rutaService.borrar(ruta);
        redirect.addFlashAttribute("aviso", "Ruta «" + ruta.getNombre() + "» eliminada");
        return "redirect:/rutas";
    }

    // ---------- Mapa general ----------

    @GetMapping("/mapa")
    public String mapa(Authentication auth, Model model) {
        usuarioObligatorio(auth);
        return "app/mapa";
    }

    /** Todas las rutas del usuario con su trazada simplificada, para pintarlas juntas. */
    @GetMapping("/mapa/trazadas")
    @ResponseBody
    public List<Map<String, Object>> trazadas(Authentication auth) {
        Usuario usuario = usuarioObligatorio(auth);

        // Cada ruta, partida en tramos donde no hubo GPS o hay un salto imposible
        Map<Long, List<List<double[]>>> tramosPorRuta = new HashMap<>();
        Map<Long, double[]> anteriores = new HashMap<>();
        for (Object[] fila : datosRepository.coordenadasDeUsuario(usuario)) {
            double lat = ((Number) fila[1]).doubleValue();
            double lon = ((Number) fila[2]).doubleValue();
            Long rutaId = (Long) fila[0];
            if (!Trazada.conGps(lat, lon)) {
                anteriores.remove(rutaId);
                continue;
            }
            List<List<double[]>> tramos = tramosPorRuta.computeIfAbsent(rutaId, k -> new ArrayList<>());
            double[] anterior = anteriores.put(rutaId, new double[]{lat, lon});
            if (anterior == null || Trazada.haySalto(anterior[0], anterior[1], lat, lon)) tramos.add(new ArrayList<>());
            tramos.get(tramos.size() - 1).add(new double[]{lat, lon});
        }

        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Ruta ruta : rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(usuario)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ruta.getId());
            item.put("nombre", ruta.getNombre());
            item.put("fecha", ruta.getFecha() == null ? null : ruta.getFecha().toString());
            item.put("distanciaKm", ruta.getDistanciaKm());
            item.put("duracionSegundos", ruta.getDuracionSegundos());
            item.put("inclinacionMaxima", Math.abs(ruta.getInclinacionMaxima()));
            item.put("tramos", simplificar(tramosPorRuta.getOrDefault(ruta.getId(), List.of())));
            resultado.add(item);
        }
        return resultado;
    }

    // ---------- Utilidades ----------

    private Usuario usuarioObligatorio(Authentication auth) {
        Usuario usuario = usuarioService.usuarioActual(auth);
        if (usuario == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return usuario;
    }

    private Ruta rutaDelUsuario(Long id, Authentication auth) {
        return rutaRepository.findByIdAndUsuario(id, usuarioObligatorio(auth))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ruta no encontrada"));
    }

    /** Se queda con 1 de cada N puntos de la ruta (siempre con el primero y el último de cada tramo). */
    private static List<List<double[]>> simplificar(List<List<double[]>> tramos) {
        int total = tramos.stream().mapToInt(List::size).sum();
        if (total <= PUNTOS_MAX_MAPA_GENERAL) return tramos;
        int paso = (int) Math.ceil(total / (double) PUNTOS_MAX_MAPA_GENERAL);
        List<List<double[]>> resultado = new ArrayList<>();
        for (List<double[]> puntos : tramos) {
            List<double[]> tramo = new ArrayList<>();
            for (int i = 0; i < puntos.size(); i += paso) tramo.add(puntos.get(i));
            tramo.add(puntos.get(puntos.size() - 1));
            resultado.add(tramo);
        }
        return resultado;
    }
}
