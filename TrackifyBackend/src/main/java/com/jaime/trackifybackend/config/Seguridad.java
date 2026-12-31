package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/**
 * Dos cadenas de seguridad separadas:
 *  1. /api/**  → app móvil: sin sesión, solo token JWT (Bearer). Sin token válido → 401.
 *  2. Resto    → web: sesión con cookie, login con formulario o Google, recordarme y CSRF.
 */
@Configuration
@EnableWebSecurity
public class Seguridad {

    @Value("${app.rememberme.key}")
    private String rememberMeKey;

    @Autowired
    private DetallesUsuarioService detallesUsuarioService;

    @Autowired
    private JWTAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private GoogleLoginExitoHandler googleLoginExitoHandler;

    /** Las rutas de los controladores; sirve para distinguir "página privada" de "página que no existe". */
    @Autowired
    @Lazy
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping rutasControladores;

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /** Donde se guarda la sesión de la web (lo usa también el auto-login tras registrarse). */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** El filtro JWT solo debe ejecutarse dentro de la cadena de la API, no como filtro global. */
    @Bean
    public FilterRegistrationBean<JWTAuthenticationFilter> registroFiltroJwt(JWTAuthenticationFilter filtro) {
        FilterRegistrationBean<JWTAuthenticationFilter> registro = new FilterRegistrationBean<>(filtro);
        registro.setEnabled(false);
        return registro;
    }

    // ---------- 1. API REST para la app Android ----------
    @Bean
    @Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**", "/api/ping").permitAll()
                        .anyRequest().authenticated()
                )
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // ---------- 2. Web ----------
    @Bean
    @Order(2)
    public SecurityFilterChain webFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/login", "/registro", "/error",
                                "/recuperar", "/restablecer", "/verificar", "/reenviar-verificacion", "/.well-known/assetlinks.json", "/privacidad", "/normas", "/descargar", "/descargar/**",
                                "/css/**", "/js/**", "/img/**", "/favicon.svg").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .securityContext(ctx -> ctx.securityContextRepository(securityContextRepository()))

                // Sin sesión: si la página existe → al login; si no existe → 404 (antes también mandaba al login)
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) -> {
                    if (existeRuta(request)) {
                        alLogin.commence(request, response, authException);
                    } else {
                        response.sendError(HttpStatus.NOT_FOUND.value());
                    }
                }))

                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("contrasenia")
                        .defaultSuccessUrl("/panel")
                        // Cuenta bloqueada por un admin o sin verificar el correo → aviso propio;
                        // si no, "correo o contraseña incorrectos"
                        .failureHandler((request, response, ex) -> response.sendRedirect(request.getContextPath() +
                                (ex instanceof DisabledException ? "/login?bloqueada"
                                        : ex instanceof LockedException ? "/login?sinVerificar" : "/login?error")))
                        .permitAll()
                )

                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .successHandler(googleLoginExitoHandler)
                        .failureUrl("/login?errorGoogle")
                )

                .rememberMe(remember -> remember
                        .key(rememberMeKey)
                        .tokenValiditySeconds(60 * 60 * 24 * 30) // 30 días
                        .userDetailsService(detallesUsuarioService)
                        .rememberMeParameter("recordarme")
                )

                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID", "remember-me")
                        .permitAll()
                );
        // Si un admin bloquea o borra la cuenta, la sesión abierta se cierra en la siguiente petición
        http.addFilterAfter(new CuentaBloqueadaFilter(detallesUsuarioService), AnonymousAuthenticationFilter.class);
        // CSRF queda activado (por defecto): Thymeleaf mete el token en los formularios con th:action
        return http.build();
    }

    private final AuthenticationEntryPoint alLogin = new LoginUrlAuthenticationEntryPoint("/login");

    /** ¿Hay algún controlador para esta URL? Ante la duda (p. ej. método distinto) se trata como que existe. */
    private boolean existeRuta(HttpServletRequest request) {
        try {
            return rutasControladores.getHandler(request) != null;
        } catch (Exception e) {
            return true;
        }
    }
}
