package com.mpazpro3.backend.service;

import com.mpazpro3.backend.dto.ActualizarMetaRequest;
import com.mpazpro3.backend.dto.ActualizarProgresoRequest;
import com.mpazpro3.backend.repository.EstudianteRepository;
import com.mpazpro3.backend.repository.MetaEstudioRepository;
import com.mpazpro3.backend.repository.ProgresoRepository;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AislamientoEstudiantesTest {

    private final MetaEstudioRepository metas =
            mock(MetaEstudioRepository.class);

    private final ProgresoRepository progresos =
            mock(ProgresoRepository.class);

    private final EstudianteRepository estudiantes =
            mock(EstudianteRepository.class);

    private final MetaEstudioService servicioMetas =
            new MetaEstudioService(metas, estudiantes);

    private final ProgresoService servicioProgresos =
            new ProgresoService(progresos, estudiantes);

    private void verificar404(Runnable operacion) {
        ResponseStatusException error =
                assertThrows(ResponseStatusException.class, operacion::run);

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void estudianteNoPuedeConsultarMetaAjena() {
        when(metas.findByIdAndEstudiante_Id(100L, 2L))
                .thenReturn(Optional.empty());

        verificar404(() -> servicioMetas.obtener(100L, 2L));

        verify(metas).findByIdAndEstudiante_Id(100L, 2L);
        verify(metas, never()).findById(anyLong());
    }

    @Test
    void estudianteNoPuedeActualizarMetaAjena() {
        ActualizarMetaRequest datos = mock(ActualizarMetaRequest.class);

        when(metas.findByIdAndEstudiante_Id(100L, 2L))
                .thenReturn(Optional.empty());

        verificar404(() -> servicioMetas.actualizar(100L, 2L, datos));

        verify(metas, never()).save(any());
    }

    @Test
    void estudianteNoPuedeEliminarMetaAjena() {
        when(metas.findByIdAndEstudiante_Id(100L, 2L))
                .thenReturn(Optional.empty());

        verificar404(() -> servicioMetas.eliminar(100L, 2L));

        verify(metas, never()).delete(any());
    }

    @Test
    void listadoMetasSoloConsultaEstudianteAutenticado() {
        when(metas.findByEstudiante_IdOrderByIdDesc(2L))
                .thenReturn(List.of());

        assertTrue(servicioMetas.listar(2L).isEmpty());

        verify(metas).findByEstudiante_IdOrderByIdDesc(2L);
        verify(metas, never()).findAll();
    }

    @Test
    void estudianteNoPuedeConsultarProgresoAjeno() {
        when(progresos.findByIdAndEstudianteId(200L, 2L))
                .thenReturn(Optional.empty());

        verificar404(() -> servicioProgresos.obtener(200L, 2L));

        verify(progresos).findByIdAndEstudianteId(200L, 2L);
        verify(progresos, never()).findById(anyLong());
    }

    @Test
    void estudianteNoPuedeActualizarProgresoAjeno() {
        ActualizarProgresoRequest datos =
                mock(ActualizarProgresoRequest.class);

        when(datos.ejerciciosRespondidos()).thenReturn(5);
        when(datos.respuestasCorrectas()).thenReturn(3);

        when(progresos.findByIdAndEstudianteId(200L, 2L))
                .thenReturn(Optional.empty());

        verificar404(() ->
                servicioProgresos.actualizar(200L, 2L, datos));

        verify(progresos, never()).save(any());
    }

    @Test
    void listadoProgresoSoloConsultaEstudianteAutenticado() {
        when(progresos.findByEstudianteIdOrderByAsignaturaAsc(2L))
                .thenReturn(List.of());

        assertTrue(servicioProgresos.listar(2L).isEmpty());

        verify(progresos).findByEstudianteIdOrderByAsignaturaAsc(2L);
        verify(progresos, never()).findAll();
    }

    @Test
    void estudianteNoPuedeConsultarAsignaturaAjena() {
        when(progresos.findByEstudianteIdAndAsignatura(
                2L, "matematicas"))
                .thenReturn(Optional.empty());

        verificar404(() ->
                servicioProgresos.obtenerPorAsignatura(
                        2L, "Matematicas"));

        verify(progresos).findByEstudianteIdAndAsignatura(
                2L, "matematicas");
    }
}