package com.jaime.trackifybackend.services.impl;

import com.jaime.trackifybackend.services.LimpiaFotosTest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** El almacén de fotos contra un servidor de pega: nada llega a Supabase con la ubicación dentro. */
class SubirArchivosServiceTest {

    private final Map<String, byte[]> guardadas = new ConcurrentHashMap<>();
    private HttpServer servidor;
    private SubirArchivosService almacen;

    @BeforeEach
    void arrancar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/storage/v1/object/", ex -> {
            String ruta = ex.getRequestURI().getPath().replace("/public/", "/");
            if (ex.getRequestMethod().equals("POST")) guardadas.put(ruta, ex.getRequestBody().readAllBytes());
            byte[] cuerpo = guardadas.getOrDefault(ruta, new byte[0]);
            ex.sendResponseHeaders(guardadas.containsKey(ruta) ? 200 : 404, cuerpo.length == 0 ? -1 : cuerpo.length);
            if (cuerpo.length > 0) ex.getResponseBody().write(cuerpo);
            ex.close();
        });
        servidor.start();
        almacen = new SubirArchivosService("http://localhost:" + servidor.getAddress().getPort(), "clave", "fotos");
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    void lasFotosSeGuardanYSeDescarganSinUbicacion() throws IOException {
        String url = almacen.subir(LimpiaFotosTest.jpgConUbicacion(6), "image/jpeg", "rutas");

        assertThat(guardadas).hasSize(1);
        assertThat(LimpiaFotosTest.texto(guardadas.values().iterator().next())).doesNotContain(LimpiaFotosTest.SECRETO);
        assertThat(almacen.descargar(url)).isEqualTo(guardadas.values().iterator().next());
    }

    @Test
    void soloDescargaFotosNuestrasYQueExistan() {
        assertThatThrownBy(() -> almacen.descargar("https://otro.com/a.jpg")).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> almacen.descargar(almacen.prefijoPublico() + "../privado.jpg")).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> almacen.descargar(almacen.prefijoPublico() + "rutas/no-existe.jpg")).isInstanceOf(IOException.class);
    }
}
