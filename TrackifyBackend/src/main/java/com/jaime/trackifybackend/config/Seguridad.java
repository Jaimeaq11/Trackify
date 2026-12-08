package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class Seguridad {

    @Value("${app.rememberme.key}")
    private String rememberMeKey;

    @Autowired
    private DetallesUsuarioService detallesUsuarioService;

    @Autowired
    private JWTAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public org.springframework.security.authentication.AuthenticationManager authenticationManager(
            org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        // Rutas públicas (web + endpoint de login móvil)
                        .requestMatchers("/", "/login", "/registrar", "/usuario/**", "/css/**", "/imagenes/**", "/js/**", "/api/auth/**", "/api/check-email", "/error").permitAll()
                        // Todoo lo demás (incluido /api/rutas/**) exige estar autenticado
                        .anyRequest().authenticated()
                )

                // 2. Login Manual (Formulario)
                .formLogin(form -> form
                        .loginPage("/login")        // Tu HTML
                        .loginProcessingUrl("/login") // Spring escuchará el POST en esta URL automáticamente
                        .usernameParameter("email")
                        .passwordParameter("contrasenia")
                        .defaultSuccessUrl("/", true) // Si entra bien, a la home
                        .failureUrl("/login?error") // Si falla, de vuelta al login con error
                        .permitAll()
                )

                // 3. Login con Google
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                )

                // 4. Configuración de Remember Me (Recordarme)
                .rememberMe(remember -> remember
                        .key(rememberMeKey) // Una clave para firmar la cookie
                        .tokenValiditySeconds(604800) // 7 días de validez (en segundos)
                        .userDetailsService(detallesUsuarioService) //conectamos el remember-me con la bd
                        .rememberMeParameter("remember-me") // Nombre del input en el formulario (si lo usaras)
                )

                // 5. En la API (app móvil) sin token válido se responde 401 en vez de redirigir
                // al formulario de /login: así la app sabe que la sesión ha caducado
                .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        request -> request.getRequestURI().startsWith("/api/")
                ))

                // 4. Deshabilitamos CSRF por ahora para que tus formularios POST normales sigan funcionando
                .csrf(csrf -> csrf.disable())

                .logout(logout -> logout
                        .logoutUrl("/logout") // La URL que activará el logout
                        .logoutSuccessUrl("/") // A dónde redirigir tras éxito
                        .invalidateHttpSession(true) // Borrar la sesión
                        .clearAuthentication(true) // Limpiar datos de autenticación
                        .deleteCookies("JSESSIONID") // Borrar la cookie de sesión
                        .permitAll()
                )

        .addFilterBefore(jwtAuthenticationFilter, org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}