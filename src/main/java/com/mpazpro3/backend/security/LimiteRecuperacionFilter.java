package com.mpazpro3.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.concurrent.TimeUnit;

/** Limite local a una instancia. Caddy debe sobrescribir X-MPAZ-Client-IP. */
@Component
public class LimiteRecuperacionFilter extends OncePerRequestFilter {
    private static final String BASE = "/api/estudiantes/recuperacion/";
    private static final long VENTANA = TimeUnit.SECONDS.toNanos(60);
    private final LongSupplier reloj;
    private final Contador solicitudes = new Contador(10, 60);
    private final Contador confirmaciones = new Contador(20, 120);

    public LimiteRecuperacionFilter() { this(System::nanoTime); }
    LimiteRecuperacionFilter(LongSupplier reloj) { this.reloj = reloj; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        return !"POST".equals(request.getMethod()) ||
            !(ruta.equals(BASE + "solicitar") || ruta.equals(BASE + "confirmar"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        Contador contador = ruta.equals(BASE + "solicitar") ? solicitudes : confirmaciones;
        if (!contador.permitir(ip(request), reloj.getAsLong())) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setHeader("Cache-Control", "no-store");
            return;
        }
        chain.doFilter(request, response);
    }

    private static String ip(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        // Nunca confiar en el encabezado de un cliente directo.
        if ("127.0.0.1".equals(peer) || "::1".equals(peer) ||
                "0:0:0:0:0:0:0:1".equals(peer) || "::ffff:127.0.0.1".equals(peer)) {
            String proxy = request.getHeader("X-MPAZ-Client-IP");
            // Caddy proporciona una sola direccion numerica, no una lista.
            if (proxy != null && proxy.length() <= 45 &&
                    (proxy.matches("[0-9.]+") ||
                     (proxy.contains(":") && proxy.matches("[0-9a-fA-F:.]+")))) {
                return proxy;
            }
        }
        return peer == null ? "desconocido" : peer;
    }

    private static final class Contador {
        private final int porIp;
        private final int global;
        private final Map<String, Integer> ips = new HashMap<>();
        private long inicio;
        private int total;
        private boolean iniciado;

        Contador(int porIp, int global) { this.porIp = porIp; this.global = global; }

        synchronized boolean permitir(String ip, long ahora) {
            if (!iniciado || ahora - inicio >= VENTANA) {
                inicio = ahora;
                iniciado = true;
                total = 0;
                ips.clear();
            }
            int usadas = ips.getOrDefault(ip, 0);
            if (total >= global || usadas >= porIp) return false;
            ips.put(ip, usadas + 1);
            total++;
            return true;
        }
    }
}
