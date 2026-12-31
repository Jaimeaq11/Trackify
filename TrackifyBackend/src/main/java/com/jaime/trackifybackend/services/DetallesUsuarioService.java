package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.comunidad.BorradosComunidad;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import com.jaime.trackifybackend.repositories.DispositivoRepository;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.MotoRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class DetallesUsuarioService implements UserDetailsService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DispositivoRepository dispositivoRepository;

    @Autowired
    private MotoRepository motoRepository;

    @Autowired
    private FotoRutaRepository fotoRutaRepository;

    @Autowired
    private ISubirArchivosService almacen;

    @Autowired
    private BorradosComunidad comunidad;

    public boolean existeEmail(String email) {
        return usuarioRepository.existsByEmail(email);
    }

    public Usuario buscarUsuarioPorEmail(String email) {
        return usuarioRepository.findByEmail(email).orElse(null);
    }

    /** Guarda un usuario nuevo cifrando su contraseña (registro). */
    public void guardarUsuario(Usuario usuario) {
        usuario.setContrasenia(passwordEncoder.encode(usuario.getContrasenia()));
        usuarioRepository.save(usuario);
    }

    /** Guarda cambios de un usuario existente (sin tocar la contraseña, que ya está cifrada). */
    public Usuario actualizar(Usuario usuario) {
        return usuarioRepository.save(usuario);
    }

    /** Cambia la contraseña (la cifra con BCrypt). */
    public void cambiarContrasenia(Usuario usuario, String nueva) {
        usuario.setContrasenia(passwordEncoder.encode(nueva));
        // Cierra las sesiones abiertas en otros sitios (JWT del móvil y sesiones web)
        usuario.setVersionSesion(usuario.getVersionSesion() + 1);
        usuarioRepository.save(usuario);
    }

    /**
     * Borra la cuenta con todo lo suyo: rutas (con sus puntos y fotos), motos y enlaces
     * de recuperación. Sus dispositivos no se borran: quedan libres para vincularlos de nuevo.
     * También quita sus fotos del almacén.
     */
    @Transactional
    public void eliminar(Usuario usuario) {
        List<String> fotos = new ArrayList<>(RutaService.urls(fotoRutaRepository.deUsuario(usuario)));
        fotos.add(usuario.getFotoURL());
        motoRepository.findByUsuarioOrderByIdAsc(usuario).forEach(m -> fotos.add(m.getFotoURL()));

        comunidad.alEliminarCuenta(usuario.getId());
        dispositivoRepository.liberarDeUsuario(usuario);
        usuarioRepository.delete(usuario);
        usuarioRepository.flush();

        fotos.forEach(almacen::borrar);
    }

    /**
     * Usuario de la sesión actual, venga del formulario, de "recordarme", del JWT
     * o de Google (en ese caso el nombre de la autenticación es el id de Google,
     * así que el email se saca de los atributos).
     */
    public Usuario usuarioActual(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        String email = (auth.getPrincipal() instanceof OAuth2User google)
                ? google.getAttribute("email")
                : auth.getName();
        return email == null ? null : buscarUsuarioPorEmail(email);
    }

    public Usuario procesarLoginGoogle(String email, String nombre, String fotoGoogle) {

        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);

        if (usuario == null) {
            // Usuario nuevo: se registra automáticamente
            usuario = new Usuario();
            usuario.setEmail(email);
            usuario.setNombre(nombre);
            usuario.setFotoURL(fotoGoogle);
            // Contraseña interna aleatoria: entra por Google, nadie la conoce
            // (con una fija cualquiera podría entrar por /api/auth/login sabiendo el email)
            usuario.setContrasenia(passwordEncoder.encode(UUID.randomUUID().toString()));

            usuarioRepository.save(usuario);
        } else if (!usuario.isVerificado()) {
            // Cuenta registrada con este correo pero sin verificar: Google demuestra que el correo es suyo.
            // Se verifica y se cambia la contraseña, por si la puso otra persona que usó su correo
            usuario.setVerificado(true);
            usuario.setContrasenia(passwordEncoder.encode(UUID.randomUUID().toString()));
            usuario.setVersionSesion(usuario.getVersionSesion() + 1);
            if (fotoGoogle != null && (usuario.getFotoURL() == null || usuario.getFotoURL().isBlank())) {
                usuario.setFotoURL(fotoGoogle);
            }
            usuarioRepository.save(usuario);
        } else {
            // Ya existe: solo ponemos la foto de Google si no tiene ninguna,
            // para no pisar la que haya subido desde la app o la web
            if (fotoGoogle != null && (usuario.getFotoURL() == null || usuario.getFotoURL().isBlank())) {
                usuario.setFotoURL(fotoGoogle);
                usuarioRepository.save(usuario);
            }
        }

        return usuario;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        // Una cuenta bloqueada por un admin queda "disabled" y una sin verificar el correo queda "locked":
        // Spring no deja entrar a ninguna de las dos, y así se distingue el mensaje que se enseña
        return User.withUsername(usuario.getEmail())
                .password(usuario.getContrasenia())
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().toUpperCase())))
                .disabled(usuario.isBloqueado())
                .accountLocked(!usuario.isVerificado())
                .build();
    }
}
