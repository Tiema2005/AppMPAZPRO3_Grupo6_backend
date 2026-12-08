package com.mpazpro3.backend.service;

import com.mpazpro3.backend.dto.EstudianteResponse;
import com.mpazpro3.backend.entity.Estudiante;
import com.mpazpro3.backend.entity.RolUsuario;
import com.mpazpro3.backend.repository.EstudianteRepository;
import com.mpazpro3.backend.dto.ProgresoResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class RolesService {

    private final EstudianteRepository usuarios;
    private final ProgresoService progresos;

    public RolesService(EstudianteRepository usuarios, ProgresoService progresos) {
        this.usuarios = usuarios;
        this.progresos = progresos;
    }

    @Transactional(readOnly = true)
    public EstudianteResponse yo(HttpServletRequest request) {
        return respuesta(usuarioAutenticado(request));
    }

    @Transactional(readOnly = true)
    public List<EstudianteResponse> usuarios(HttpServletRequest request) {
        exigirAdmin(request);
        return usuarios.findAll().stream().map(this::respuesta).toList();
    }

    @Transactional
    public EstudianteResponse modificarRol(
            HttpServletRequest request, Long id, RolUsuario nuevoRol) {
        Estudiante administrador = exigirAdmin(request);
        if (administrador.getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No puedes modificar tu propio rol");
        }
        Estudiante objetivo = buscar(id);
        if (objetivo.getRol() == RolUsuario.APODERADO
                && nuevoRol != RolUsuario.APODERADO
                && usuarios.existsByApoderadoId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Desvincula primero los alumnos de este apoderado");
        }
        objetivo.setRol(nuevoRol);
        if (nuevoRol != RolUsuario.ESTUDIANTE) {
            objetivo.setApoderadoId(null);
        }
        return respuesta(usuarios.save(objetivo));
    }

    @Transactional
    public EstudianteResponse vincularApoderado(
            HttpServletRequest request, Long alumnoId, Long apoderadoId) {
        exigirAdmin(request);
        Estudiante alumno = buscar(alumnoId);
        if (alumno.getRol() != RolUsuario.ESTUDIANTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El usuario seleccionado no es estudiante");
        }
        if (apoderadoId != null) {
            Estudiante apoderado = buscar(apoderadoId);
            if (apoderado.getRol() != RolUsuario.APODERADO) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El usuario vinculado no tiene rol APODERADO");
            }
        }
        alumno.setApoderadoId(apoderadoId);
        return respuesta(usuarios.save(alumno));
    }

    @Transactional(readOnly = true)
    public List<EstudianteResponse> alumnos(HttpServletRequest request) {
        Estudiante usuario = usuarioAutenticado(request);
        List<Estudiante> resultado = switch (usuario.getRol()) {
            case ADMINISTRADOR -> usuarios.findByRol(RolUsuario.ESTUDIANTE);
            case DOCENTE -> usuarios.findByRolAndCurso(RolUsuario.ESTUDIANTE,
                    usuario.getCurso());
            case APODERADO -> usuarios.findByRolAndApoderadoId(
                    RolUsuario.ESTUDIANTE, usuario.getId());
            case ESTUDIANTE -> throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permisos para consultar alumnos");
        };
        return resultado.stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public List<ProgresoResponse> progresoAlumno(HttpServletRequest request, Long alumnoId) {
        Estudiante usuario = usuarioAutenticado(request);
        Estudiante alumno = buscar(alumnoId);
        if (alumno.getRol() != RolUsuario.ESTUDIANTE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Alumno no encontrado");
        }
        boolean permitido = switch (usuario.getRol()) {
            case ADMINISTRADOR -> true;
            case DOCENTE -> usuario.getCurso().equals(alumno.getCurso());
            case APODERADO -> usuario.getId().equals(alumno.getApoderadoId());
            case ESTUDIANTE -> false;
        };
        if (!permitido) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para consultar este progreso");
        }
        return progresos.listar(alumnoId);
    }

    private Estudiante exigirAdmin(HttpServletRequest request) {
        Estudiante usuario = usuarioAutenticado(request);
        if (usuario.getRol() != RolUsuario.ADMINISTRADOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Se requiere rol ADMINISTRADOR");
        }
        return usuario;
    }

    private Estudiante usuarioAutenticado(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        if (sesion == null || !(sesion.getAttribute("estudianteId") instanceof Long id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Debes iniciar sesion");
        }
        // Consultar la base en cada solicitud impide conservar permisos obsoletos
        // cuando el administrador cambia un rol.
        return usuarios.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Cuenta no encontrada"));
    }

    private Estudiante buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Usuario no encontrado"));
    }

    private EstudianteResponse respuesta(Estudiante e) {
        return new EstudianteResponse(e.getId(), e.getNombre(),
                e.getCorreo(), e.getCurso(), e.getRol().name());
    }
}
