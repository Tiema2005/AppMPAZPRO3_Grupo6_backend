package com.mpazpro3.backend.security;

import com.mpazpro3.backend.repository.EstudianteRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Objects;

@Component
public class RevocacionSesionFilter extends OncePerRequestFilter {
    private final EstudianteRepository estudiantes;

    public RevocacionSesionFilter(EstudianteRepository estudiantes) {
        this.estudiantes = estudiantes;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI().substring(request.getContextPath().length());
        if (!uri.startsWith("/api/")) return true;
        return "POST".equals(request.getMethod()) && (
            uri.equals("/api/estudiantes/login") ||
            uri.equals("/api/estudiantes/registro") ||
            uri.equals("/api/estudiantes/logout") ||
            uri.equals("/api/estudiantes/recuperacion/solicitar") ||
            uri.equals("/api/estudiantes/recuperacion/confirmar"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            Object id;
            Object huella;
            try {
                id = sesion.getAttribute("estudianteId");
                huella = sesion.getAttribute(HuellaSesion.ATRIBUTO);
            } catch (IllegalStateException ex) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            if (id instanceof Long estudianteId) {
                String actual = estudiantes.findById(estudianteId)
                    .map(e -> HuellaSesion.de(e.getPasswordHash())).orElse(null);
                if (!(huella instanceof String) || actual == null || !Objects.equals(huella, actual)) {
                    try { sesion.invalidate(); } catch (IllegalStateException ignorada) {}
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Sesion expirada");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
