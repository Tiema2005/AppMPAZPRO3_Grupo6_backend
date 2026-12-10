package com.mpazpro3.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class LimiteRecuperacionFilterTest {
    private final AtomicLong reloj = new AtomicLong();
    private final LimiteRecuperacionFilter filtro = new LimiteRecuperacionFilter(reloj::get);
    private static final String BASE = "/api/estudiantes/recuperacion/";

    private int enviar(String ruta, String ip, String encabezado) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", ruta);
        req.setRemoteAddr(ip);
        if (encabezado != null) req.addHeader("X-MPAZ-Client-IP", encabezado);
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filtro.doFilter(req, res, chain);
        if (res.getStatus() == 429) {
            assertEquals("60", res.getHeader("Retry-After"));
            assertNull(chain.getRequest());
        } else {
            assertSame(req, chain.getRequest());
        }
        return res.getStatus();
    }
    @Test void limitaSolicitudesYReabreVentana() throws Exception {
        for (int i = 0; i < 10; i++) assertEquals(200, enviar(BASE+"solicitar", "192.0.2.1", null));
        assertEquals(429, enviar(BASE+"solicitar", "192.0.2.1", null));
        assertEquals(200, enviar(BASE+"solicitar", "192.0.2.2", null));
        reloj.addAndGet(TimeUnit.SECONDS.toNanos(60));
        assertEquals(200, enviar(BASE+"solicitar", "192.0.2.1", null));
    }
    @Test void separaConfirmacionesYNoAfectaLogin() throws Exception {
        for (int i = 0; i < 20; i++) assertEquals(200, enviar(BASE+"confirmar", "192.0.2.1", null));
        assertEquals(429, enviar(BASE+"confirmar", "192.0.2.1", null));
        assertEquals(200, enviar(BASE+"solicitar", "192.0.2.1", null));
        assertEquals(200, enviar("/api/estudiantes/login", "192.0.2.1", null));
    }
    @Test void aplicaLimiteGlobalAunqueCambieIp() throws Exception {
        for (int i = 1; i <= 60; i++) assertEquals(200, enviar(BASE+"solicitar", "192.0.2."+i, null));
        assertEquals(429, enviar(BASE+"solicitar", "192.0.2.61", null));
    }
    @Test void noConfiaEnEncabezadosDeClientesDirectos() throws Exception {
        for (int i = 1; i <= 10; i++) assertEquals(200, enviar(BASE+"solicitar", "192.0.2.1", "198.51.100."+i));
        assertEquals(429, enviar(BASE+"solicitar", "192.0.2.1", "198.51.100.11"));
    }
    @Test void distingueClientesDetrasDeProxyLocal() throws Exception {
        for (int i = 0; i < 10; i++) assertEquals(200, enviar(BASE+"solicitar", "127.0.0.1", "192.0.2.1"));
        assertEquals(429, enviar(BASE+"solicitar", "127.0.0.1", "192.0.2.1"));
        assertEquals(200, enviar(BASE+"solicitar", "127.0.0.1", "192.0.2.2"));
    }
}
