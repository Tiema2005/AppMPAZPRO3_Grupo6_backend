package com.mpazpro3.backend.controller;

import com.mpazpro3.backend.dto.*;
import com.mpazpro3.backend.service.EstudianteService;
import com.mpazpro3.backend.service.RolesService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/roles")
public class RegistroRolesController {
    private final RolesService roles;
    private final EstudianteService estudiantes;
    public RegistroRolesController(RolesService roles, EstudianteService estudiantes) {
        this.roles = roles;
        this.estudiantes = estudiantes;
    }
    @PostMapping("/invitaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitacionRegistroResponse invitacion(@Valid @RequestBody CrearInvitacionRequest datos, HttpServletRequest request) {
        return estudiantes.crearInvitacion(roles.yo(request).id(), datos);
    }
    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public EstudianteResponse crear(@Valid @RequestBody RegistroEstudianteRequest datos, HttpServletRequest request) {
        return estudiantes.crearPorAdministrador(roles.yo(request).id(), datos);
    }
}
