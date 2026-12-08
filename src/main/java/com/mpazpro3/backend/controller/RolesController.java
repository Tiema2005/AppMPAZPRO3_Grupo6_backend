package com.mpazpro3.backend.controller;

import com.mpazpro3.backend.dto.EstudianteResponse;
import com.mpazpro3.backend.dto.ModificarRolRequest;
import com.mpazpro3.backend.dto.VincularApoderadoRequest;
import com.mpazpro3.backend.dto.ProgresoResponse;
import com.mpazpro3.backend.service.RolesService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/roles")
public class RolesController {

    private final RolesService roles;

    public RolesController(RolesService roles) {
        this.roles = roles;
    }

    @GetMapping("/yo")
    public EstudianteResponse yo(HttpServletRequest request) {
        return roles.yo(request);
    }

    @GetMapping("/usuarios")
    public List<EstudianteResponse> usuarios(HttpServletRequest request) {
        return roles.usuarios(request);
    }

    @PutMapping("/usuarios/{id}/rol")
    public EstudianteResponse modificarRol(@PathVariable Long id,
            @Valid @RequestBody ModificarRolRequest datos, HttpServletRequest request) {
        return roles.modificarRol(request, id, datos.rol());
    }

    @GetMapping("/alumnos")
    public List<EstudianteResponse> alumnos(HttpServletRequest request) {
        return roles.alumnos(request);
    }

    @GetMapping("/alumnos/{id}/progreso")
    public List<ProgresoResponse> progresoAlumno(
            @PathVariable Long id, HttpServletRequest request) {
        return roles.progresoAlumno(request, id);
    }

    @PutMapping("/alumnos/{id}/apoderado")
    public EstudianteResponse vincularApoderado(@PathVariable Long id,
            @RequestBody VincularApoderadoRequest datos,
            HttpServletRequest request) {
        return roles.vincularApoderado(request, id, datos.apoderadoId());
    }
}
