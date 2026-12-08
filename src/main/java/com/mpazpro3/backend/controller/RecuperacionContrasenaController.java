package com.mpazpro3.backend.controller;

import com.mpazpro3.backend.dto.ConfirmarRecuperacionRequest;
import com.mpazpro3.backend.dto.SolicitarRecuperacionRequest;
import com.mpazpro3.backend.service.RecuperacionContrasenaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/estudiantes/recuperacion")
public class RecuperacionContrasenaController {

    private final RecuperacionContrasenaService servicio;

    public RecuperacionContrasenaController(RecuperacionContrasenaService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/solicitar")
    public ResponseEntity<Void> solicitar(@Valid @RequestBody SolicitarRecuperacionRequest datos) {
        servicio.solicitar(datos.correo());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(
            @Valid @RequestBody ConfirmarRecuperacionRequest datos,
            HttpServletRequest request) {
        servicio.confirmar(datos.codigo(), datos.nuevaContrasena());
        HttpSession sesion = request.getSession(false);
        if (sesion != null) sesion.invalidate();
        return ResponseEntity.noContent().build();
    }
}
