package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Inicializador {

    @Autowired
    private DetallesUsuarioService detallesUsuarioService;

    @Value("${CONTRASENIA_ADMIN}")
    private String contraseniaAdmin;

    @PostConstruct // <--- LA CLAVE. Esto significa: "Ejecútame al arrancar y punto"
    public void inicializarDatos() {

        if (detallesUsuarioService.buscarUsuarioPorEmail("admin@gmail.com") == null) {
            Usuario admin = new Usuario();
            admin.setNombre("admin");
            admin.setEmail("admin@gmail.com");
            admin.setContrasenia(contraseniaAdmin);
            admin.setRol("admin");

            detallesUsuarioService.guardarUsuario(admin);
            System.out.println("✅ Admin creado porque no existía.");
        }
    }
}