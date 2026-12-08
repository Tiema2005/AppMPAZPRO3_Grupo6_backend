package com.mpazpro3.backend.controller;

import com.mpazpro3.backend.service.EstudianteService;
import com.mpazpro3.backend.service.MetaEstudioService;
import com.mpazpro3.backend.service.ProgresoService;
import com.mpazpro3.backend.service.ProgresoDetalladoService;

import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({
        EstudianteController.class,
        MetaEstudioController.class,
        ProgresoController.class,
        ProgresoDetalladoController.class
})
class SeguridadControladoresTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EstudianteService estudiantes;

    @MockitoBean
    private com.mpazpro3.backend.repository.EstudianteRepository repositorioSesiones;

    @MockitoBean
    private MetaEstudioService metas;

    @MockitoBean
    private ProgresoService progresos;

    @MockitoBean
    private ProgresoDetalladoService detalles;

    @Test
    void perfilSinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/estudiantes/perfil"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(estudiantes);
    }

    @Test
    void metasSinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/metas"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(metas);
    }

    @Test
    void progresoSinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/progreso"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(progresos);
    }

    @Test
    void progresoDetalladoSinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/progreso/detalle"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(detalles);
    }

    @Test
    void listarMetasUtilizaIdDeSesion() throws Exception {
        MockHttpSession sesion = sesionEstudiante(7L);

        when(metas.listar(7L)).thenReturn(List.of());

        mvc.perform(get("/api/metas").session(sesion))
                .andExpect(status().isOk());

        verify(metas).listar(7L);
        verify(metas, never()).listar(8L);
    }

    @Test
    void metaAjenaNoSeEntrega() throws Exception {
        MockHttpSession sesion = sesionEstudiante(7L);

        when(metas.obtener(123L, 7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Meta no encontrada"
                ));

        mvc.perform(get("/api/metas/123").session(sesion))
                .andExpect(status().isNotFound());

        verify(metas).obtener(123L, 7L);
    }

    @Test
    void progresoAjenoNoSeEntrega() throws Exception {
        MockHttpSession sesion = sesionEstudiante(7L);

        when(progresos.obtener(123L, 7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Progreso no encontrado"
                ));

        mvc.perform(get("/api/progreso/123").session(sesion))
                .andExpect(status().isNotFound());

        verify(progresos).obtener(123L, 7L);
    }

    @Test
    void logoutInvalidaSesion() throws Exception {
        MockHttpSession sesion = sesionEstudiante(7L);

        mvc.perform(post("/api/estudiantes/logout").session(sesion))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertTrue(
                sesion.isInvalid(),
                "Logout debe invalidar la sesion"
        );
    }

    private MockHttpSession sesionEstudiante(Long id) {
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute("estudianteId", id);
        var cuenta = new com.mpazpro3.backend.entity.Estudiante();
        cuenta.setPasswordHash("hash-ficticio-para-prueba-de-controlador");
        when(repositorioSesiones.findById(id)).thenReturn(java.util.Optional.of(cuenta));
        sesion.setAttribute(com.mpazpro3.backend.security.HuellaSesion.ATRIBUTO,
            com.mpazpro3.backend.security.HuellaSesion.de(cuenta.getPasswordHash()));
        return sesion;
    }
}