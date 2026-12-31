package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.Respuestas.Sitio;
import com.jaime.trackifybackend.comunidad.modelos.SitioOculto;
import com.jaime.trackifybackend.comunidad.repositorios.SitioOcultoRepository;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.Trazada;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;

/**
 * Los sitios cerca de los que no se ven las rutas. Añadir uno u ocultar más vale también para lo ya publicado;
 * quitarlo u ocultar menos, solo para lo que se publique después.
 */
@Service
public class SitiosOcultosService {

    static final int MINIMO_M = 500, MAXIMO_M = 3000, POR_DEFECTO_M = 1500, MAX_SITIOS = 20;

    /** Con varias rutas cortadas a la misma distancia se puede sacar el centro del círculo: por eso no es el punto real. */
    static final double DESVIO_MAXIMO = 0.30;

    private static final SecureRandom AZAR = new SecureRandom();

    private final SitioOcultoRepository sitios;
    private final Recorridos recorridos;
    private final BorradosComunidad borrados;
    private final Acceso acceso;

    SitiosOcultosService(SitioOcultoRepository sitios, Recorridos recorridos, BorradosComunidad borrados, Acceso acceso) {
        this.sitios = sitios;
        this.recorridos = recorridos;
        this.borrados = borrados;
        this.acceso = acceso;
    }

    public List<Sitio> listar(Usuario u) {
        return sitios.findByUsuarioIdAndBorradoFalseOrderById(u.getId()).stream().map(SitiosOcultosService::respuesta).toList();
    }

    @Transactional
    public Sitio crear(Usuario u, String nombre, Double latitud, Double longitud, Integer distanciaM) {
        acceso.reservar(u.getId());
        if (sitios.findByUsuarioIdAndBorradoFalseOrderById(u.getId()).size() >= MAX_SITIOS) {
            throw ErrorUsuario.datos("Como mucho " + MAX_SITIOS + " sitios ocultos");
        }
        SitioOculto s = sitios.saveAndFlush(nuevo(u, nombre, latitud, longitud, distanciaM));
        recorridos.recalcular(u.getId());
        return respuesta(s);
    }

    @Transactional
    public Sitio editar(Usuario u, Long id, String nombre, Double latitud, Double longitud, Integer distanciaM) {
        acceso.reservar(u.getId());
        SitioOculto s = mio(u, id);
        SitioOculto cambiado = nuevo(u, nombre, latitud, longitud, distanciaM);
        if (cambiado.getLatitud() != s.getLatitud() || cambiado.getLongitud() != s.getLongitud()) {
            // Es otro sitio: el de antes sigue tapando lo ya publicado
            borrar(s);
            sitios.saveAndFlush(cambiado);
            recorridos.recalcular(u.getId());
            return respuesta(cambiado);
        }

        boolean ocultaMas = cambiado.getDistanciaM() > s.getDistanciaM();
        s.setNombre(cambiado.getNombre());
        if (cambiado.getDistanciaM() != s.getDistanciaM()) {
            // El círculo nuevo no siempre contiene al de antes, que sigue tapando lo ya publicado
            borrar(copia(s));
            ponerDistancia(s, cambiado.getDistanciaM());
        }
        sitios.saveAndFlush(s);
        if (ocultaMas) recorridos.recalcular(u.getId());
        return respuesta(s);
    }

    @Transactional
    public void borrar(Usuario u, Long id) {
        acceso.reservar(u.getId());
        borrar(mio(u, id));
    }

    private void borrar(SitioOculto s) {
        s.setBorrado(true);
        sitios.saveAndFlush(s);
        borrados.olvidarSitiosBorrados(s.getUsuario().getId());
    }

    private static SitioOculto copia(SitioOculto s) {
        SitioOculto c = new SitioOculto();
        c.setUsuario(s.getUsuario());
        c.setNombre(s.getNombre());
        c.setLatitud(s.getLatitud());
        c.setLongitud(s.getLongitud());
        c.setDistanciaM(s.getDistanciaM());
        c.setDesvioNorte(s.getDesvioNorte());
        c.setDesvioEste(s.getDesvioEste());
        c.setDistanciaMaximaM(s.getDistanciaMaximaM());
        c.setDesvioMaximaNorte(s.getDesvioMaximaNorte());
        c.setDesvioMaximaEste(s.getDesvioMaximaEste());
        return c;
    }

    private SitioOculto mio(Usuario u, Long id) {
        return sitios.findByIdAndUsuarioIdAndBorradoFalse(id, u.getId())
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Sitio no encontrado"));
    }

    private static SitioOculto nuevo(Usuario u, String nombre, Double latitud, Double longitud, Integer distanciaM) {
        if (latitud == null || longitud == null || !(Math.abs(latitud) <= 90) || !(Math.abs(longitud) <= 180)
                || !Trazada.conGps(latitud, longitud)) {
            throw ErrorUsuario.datos("Marca el sitio en el mapa");
        }
        int distancia = distanciaM == null ? POR_DEFECTO_M : distanciaM;
        if (distancia < MINIMO_M || distancia > MAXIMO_M) throw ErrorUsuario.datos("Se puede ocultar entre 500 m y 3 km");
        String limpio = nombre == null || nombre.isBlank() ? "Casa" : nombre.trim();
        if (limpio.length() > 40) throw ErrorUsuario.datos("El nombre no puede pasar de 40 caracteres");

        SitioOculto s = new SitioOculto();
        s.setUsuario(u);
        s.setNombre(limpio);
        s.setLatitud(latitud);
        s.setLongitud(longitud);
        ponerDistancia(s, distancia);
        return s;
    }

    /**
     * Cada distancia lleva su propio desvío al azar. Si se reutilizara el mismo en proporción, con un mapa publicado
     * antes de cambiarla y otro después, los dos centros quedarían en línea con la casa y se podría calcular.
     */
    static void ponerDistancia(SitioOculto s, int metros) {
        double angulo = AZAR.nextDouble() * 2 * Math.PI;
        double desvio = DESVIO_MAXIMO * Math.sqrt(AZAR.nextDouble()); // repartido por todo el círculo
        s.setDistanciaM(metros);
        s.setDesvioNorte(desvio * Math.cos(angulo));
        s.setDesvioEste(desvio * Math.sin(angulo));
        if (metros > s.getDistanciaMaximaM()) {
            s.setDistanciaMaximaM(metros);
            s.setDesvioMaximaNorte(s.getDesvioNorte());
            s.setDesvioMaximaEste(s.getDesvioEste());
        }
    }

    private static Sitio respuesta(SitioOculto s) {
        return new Sitio(s.getId(), s.getNombre(), s.getLatitud(), s.getLongitud(), s.getDistanciaM());
    }
}
