package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Perfil y eliminación de cuenta desde la app móvil (/api/usuario). */
class UserRestControllerTest extends ApiTestBase {

    @MockitoBean
    private ISubirArchivosService almacen;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RutaRepository rutaRepository;

    @Test
    void actualizarPerfilGuardaDatosYCompletaOnboarding() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");

        mockMvc.perform(put("/api/usuario/perfil")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Jaime", "pais": "España", "biografia": "Curvas", "fotoURL": ""}
                                """))
                .andExpect(status().isOk());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        assertThat(usuario.getNombre()).isEqualTo("Jaime");
        assertThat(usuario.getPais()).isEqualTo("España");
        assertThat(usuario.getBiografia()).isEqualTo("Curvas");
        assertThat(usuario.isOnboardingCompletado()).isTrue();
    }

    @Test
    void elPerfilDevuelveLoUltimoGuardadoYSinNulos() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuario.setNombre("Desde la web");
        usuario.setBiografia("Cambiada en la web");
        usuario.setPais(null);
        usuario.setFotoURL(null);
        usuarioRepository.save(usuario);

        mockMvc.perform(get("/api/usuario/perfil").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"nombre": "Desde la web", "pais": "", "biografia": "Cambiada en la web", "fotoURL": ""}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void elPerfilPideHaberIniciadoSesion() throws Exception {
        mockMvc.perform(get("/api/usuario/perfil")).andExpect(status().isUnauthorized());
    }

    @Test
    void noSePuedePonerNiBorrarLaFotoDeOtro() throws Exception {
        String ajena = "https://almacen/perfiles/de-otro.jpg";
        when(almacen.esNuestra(ajena)).thenReturn(true);
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");

        ponerFoto(token, ajena);
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().getFotoURL()).isNotEqualTo(ajena);
        ponerFoto(token, "");

        verify(almacen, never()).borrar(ajena);
    }

    @Test
    void laFotoPropiaSeConservaAlGuardarYSeBorraAlQuitarla() throws Exception {
        String mia = "https://almacen/perfiles/mia.jpg";
        when(almacen.esNuestra(mia)).thenReturn(true);
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuario.setFotoURL(mia);
        usuarioRepository.save(usuario);

        ponerFoto(token, mia);
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().getFotoURL()).isEqualTo(mia);
        verify(almacen, never()).borrar(mia);

        ponerFoto(token, "");
        verify(almacen).borrar(mia);
    }

    @Test
    void deFueraSoloSeGuardanLasFotosDeGoogle() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");
        String deGoogle = "https://lh3.googleusercontent.com/a/x";

        ponerFoto(token, deGoogle);
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().getFotoURL()).isEqualTo(deGoogle);
        for (String url : new String[]{"https://espia.com/a.jpg", "https://espia.com/.googleusercontent.com", "https://googleusercontent.com.espia.com/a"}) {
            ponerFoto(token, url);
            assertThat(usuarioRepository.findByEmail(email).orElseThrow().getFotoURL()).isEqualTo(deGoogle);
        }
    }

    private void ponerFoto(String token, String url) throws Exception {
        mockMvc.perform(put("/api/usuario/perfil").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Jaime\", \"fotoURL\": \"%s\"}".formatted(url)))
                .andExpect(status().isOk());
    }

    @Test
    void actualizarPerfilSinTokenDa401() throws Exception {
        mockMvc.perform(put("/api/usuario/perfil")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Nadie\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eliminarCuentaBorraUsuarioYRutasYElTokenDejaDeValer() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");
        long idRuta = guardarRuta(token, "Se va con la cuenta");

        mockMvc.perform(delete("/api/usuario").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(usuarioRepository.findByEmail(email)).isEmpty();
        assertThat(rutaRepository.findById(idRuta)).isEmpty();

        // El token sigue bien firmado, pero su usuario ya no existe: 401 (la app vuelve al login)
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eliminarCuentaNoTocaLasRutasDeOtros() throws Exception {
        String tokenOtro = registrarNuevo();
        long idRutaOtro = guardarRuta(tokenOtro, "De otro piloto");

        String token = registrarNuevo();
        mockMvc.perform(delete("/api/usuario").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(rutaRepository.findById(idRutaOtro)).isPresent();
    }
}
