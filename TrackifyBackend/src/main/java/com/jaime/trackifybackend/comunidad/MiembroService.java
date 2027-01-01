package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.Respuestas.Estado;
import com.jaime.trackifybackend.comunidad.Respuestas.NombreLibre;
import com.jaime.trackifybackend.comunidad.Respuestas.Visibilidad;
import com.jaime.trackifybackend.comunidad.modelos.Seguimiento;
import com.jaime.trackifybackend.comunidad.repositorios.SeguimientoRepository;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import com.jaime.trackifybackend.services.LimpiaFotos;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Entrar y salir de la comunidad, el @usuario, las normas y si la cuenta es pública. */
@Service
public class MiembroService {

    /** Subirla cuando cambien las normas: todos tendrán que aceptarlas otra vez. */
    public static final int VERSION_NORMAS = 2;

    private static final Pattern NOMBRE = Pattern.compile("^[a-z0-9._]{3,20}$");
    private static final Set<String> RESERVADOS = Set.of("admin", "administrador", "soporte", "trackify", "ayuda", "comunidad");

    private final UsuarioRepository usuarios;
    private final SeguimientoRepository seguimientos;
    private final BorradosComunidad borrados;
    private final Acceso acceso;
    private final ISubirArchivosService almacen;
    private final TransactionTemplate transaccion;

    public MiembroService(UsuarioRepository usuarios, SeguimientoRepository seguimientos, BorradosComunidad borrados,
                          Acceso acceso, ISubirArchivosService almacen, TransactionTemplate transaccion) {
        this.usuarios = usuarios;
        this.seguimientos = seguimientos;
        this.borrados = borrados;
        this.acceso = acceso;
        this.almacen = almacen;
        this.transaccion = transaccion;
    }

    static boolean normasPendientes(Usuario u) {
        return u.getNormasAceptadas() == null || u.getNormasAceptadas() < VERSION_NORMAS;
    }

    public Estado estado(Usuario u) {
        boolean dentro = u.getComunidadDesde() != null;
        long solicitudes = dentro ? seguimientos.contarSeguidores(u.getId(), Seguimiento.Estado.PENDIENTE) : 0;
        return new Estado(dentro, u.getNombreUsuario(), u.isCuentaPublica(), u.isComunidadSuspendida(),
                dentro && normasPendientes(u), (int) solicitudes, visibilidadNuevas(u));
    }

    /** Vacío si aún no lo ha elegido. */
    private static Visibilidad visibilidadNuevas(Usuario u) {
        if (u.getPublicarNuevas() == null || u.getEnsenarInclinacionNuevas() == null) return null;
        return new Visibilidad(u.getPublicarNuevas(), u.getEnsenarInclinacionNuevas());
    }

    /** Solo cambia con qué salen elegidas las próximas. Se conserva aunque salga de la comunidad. */
    public Estado cambiarVisibilidad(Usuario u, boolean publicar, boolean ensenarInclinacion) {
        u.setPublicarNuevas(publicar);
        u.setEnsenarInclinacionNuevas(ensenarInclinacion);
        usuarios.save(u);
        return estado(u);
    }

    public Estado entrar(Usuario u, String nombreUsuario, boolean mayorDe16, Integer normas, boolean publica) {
        if (u.isComunidadSuspendida()) throw new ErrorUsuario(HttpStatus.FORBIDDEN, "Tu cuenta está suspendida en la comunidad");
        if (u.getComunidadDesde() != null) return estado(u); // la app repite la petición si no le llegó la respuesta
        String nombre = validarNombre(u, nombreUsuario);
        if (!mayorDe16) throw ErrorUsuario.datos("Tienes que tener 16 años o más");
        comprobarNormas(normas);
        String anterior = limpiarFotoDePerfil(u);

        u.setNombreUsuario(nombre);
        u.setNormasAceptadas(normas);
        u.setCuentaPublica(publica);
        u.setComunidadDesde(LocalDateTime.now());
        guardar(u);
        if (anterior != null) almacen.borrar(anterior);
        return estado(u);
    }

    /** Las fotos subidas antes de que el servidor las limpiara pueden llevar la ubicación. Devuelve la que hay que borrar. */
    private String limpiarFotoDePerfil(Usuario u) {
        String url = u.getFotoURL();
        if (url == null || url.isBlank() || !almacen.esNuestra(url)) return null;
        try {
            byte[] original = almacen.descargar(url);
            byte[] limpia = LimpiaFotos.limpiar(original);
            if (Arrays.equals(original, limpia)) return null;
            u.setFotoURL(almacen.subir(limpia, LimpiaFotos.tipo(limpia), "perfiles"));
            return url;
        } catch (IOException | ErrorUsuario e) {
            throw ErrorUsuario.datos("No se ha podido preparar tu foto de perfil. Inténtalo de nuevo o cámbiala.");
        }
    }

    public Estado cambiarNombre(Usuario u, String nombreUsuario) {
        u.setNombreUsuario(validarNombre(u, nombreUsuario));
        guardar(u);
        return estado(u);
    }

    /** Solo informa, no lo reserva: quien decide es {@link #guardar}. El suyo de ahora cuenta como libre. */
    public NombreLibre nombreLibre(Usuario u, String escrito) {
        String nombre = normalizar(escrito);
        return new NombreLibre(NOMBRE.matcher(nombre).matches() && !cogido(u, nombre));
    }

    private String validarNombre(Usuario u, String escrito) {
        String nombre = normalizar(escrito);
        if (!NOMBRE.matcher(nombre).matches()) {
            throw ErrorUsuario.datos("El nombre de usuario debe tener de 3 a 20 caracteres: letras sin tilde, números, puntos o guiones bajos");
        }
        if (cogido(u, nombre)) throw nombreCogido();
        return nombre;
    }

    private static String normalizar(String escrito) {
        return escrito == null ? "" : escrito.trim().toLowerCase(Locale.ROOT);
    }

    private boolean cogido(Usuario u, String nombre) {
        return RESERVADOS.contains(nombre)
                || usuarios.findByNombreUsuario(nombre).filter(otro -> !otro.getId().equals(u.getId())).isPresent();
    }

    /** Si dos piden el mismo nombre a la vez, el segundo choca al guardar. */
    private void guardar(Usuario u) {
        try {
            usuarios.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw nombreCogido();
        }
    }

    private static ErrorUsuario nombreCogido() {
        return ErrorUsuario.datos("Ese nombre de usuario ya está cogido");
    }

    /** Al hacerla pública, quien estaba esperando pasa a seguirle. */
    public Estado cambiarPrivacidad(Usuario u, boolean publica) {
        transaccion.executeWithoutResult(t -> {
            acceso.reservar(u.getId());
            u.setCuentaPublica(publica);
            usuarios.saveAndFlush(u);
            if (publica) seguimientos.aceptarTodas(u.getId());
        });
        return estado(u);
    }

    public Estado aceptarNormas(Usuario u, Integer normas) {
        comprobarNormas(normas);
        u.setNormasAceptadas(normas);
        usuarios.save(u);
        return estado(u);
    }

    private static void comprobarNormas(Integer normas) {
        if (normas == null || normas != VERSION_NORMAS) throw ErrorUsuario.datos("Tienes que aceptar las normas actuales");
    }

    /** Borra todo lo suyo en la comunidad. Sus rutas se quedan, y si estaba suspendido lo sigue estando. */
    public void salir(Usuario u) {
        transaccion.executeWithoutResult(t -> {
            acceso.reservar(u.getId());
            borrados.alSalir(u.getId());
            u.setNombreUsuario(null);
            u.setComunidadDesde(null);
            u.setNormasAceptadas(null);
            u.setCuentaPublica(false);
            usuarios.saveAndFlush(u);
        });
    }
}
