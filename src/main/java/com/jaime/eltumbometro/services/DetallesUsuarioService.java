package com.jaime.eltumbometro.services; // O el paquete que uses

import com.jaime.eltumbometro.models.Usuario;
import com.jaime.eltumbometro.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class DetallesUsuarioService implements UserDetailsService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public boolean existeEmail(String email) {
        // Aquí el Servicio le pasa la pelota al Repositorio
        return usuarioRepository.existsByEmail(email);
    }

    public Usuario buscarUsuarioPorEmail(String email) {
        return usuarioRepository.findByEmail(email).stream().findFirst().orElse(null);
    }

    public void guardarUsuario(Usuario usuario) {

        usuario.setContrasenia(passwordEncoder.encode(usuario.getContrasenia()));
        usuarioRepository.save(usuario);
    }

    public Usuario procesarLoginGoogle(String email, String nombre, String fotoGoogle) {

        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);

        if (usuario == null) {
            // CASO A: NUEVO USUARIO (Registro automático)
            usuario = new Usuario();
            usuario.setEmail(email);
            usuario.setNombre(nombre);
            usuario.setFotoURL(fotoGoogle);
            // Le ponemos una contraseña interna aleatoria/fija porque entra por Google
            usuario.setContrasenia(passwordEncoder.encode("OAUTH_USER_GOOGLE_SECRET"));

            usuarioRepository.save(usuario);
        } else {
            // CASO B: YA EXISTE (Actualizamos foto si ha cambiado)
            if (fotoGoogle != null && !fotoGoogle.equals(usuario.getFotoURL())) {
                usuario.setFotoURL(fotoGoogle);
                usuarioRepository.save(usuario);
            }
        }

        return usuario;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // 1. Buscamos el usuario en tu BD
        Usuario usuario = usuarioRepository.findByEmail(email)
                .stream().findFirst()
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        // 2. Devolvemos el usuario en el formato que Spring Security entiende
        // OJO: Aquí mapeamos tu rol a una Authority
        return new User(
                usuario.getEmail(),
                usuario.getContrasenia(),
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().toUpperCase()))
        );
    }
}