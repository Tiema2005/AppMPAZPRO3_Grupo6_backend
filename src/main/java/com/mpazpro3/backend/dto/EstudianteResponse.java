package com.mpazpro3.backend.dto;

public record EstudianteResponse(
        Long id,
        String nombre,
        String correo,
        String curso,
        String rol
) {
    // Compatibilidad con pruebas y llamadas que emplean el constructor original.
    public EstudianteResponse(Long id, String nombre, String correo, String curso) {
        this(id, nombre, correo, curso, "ESTUDIANTE");
    }
}
