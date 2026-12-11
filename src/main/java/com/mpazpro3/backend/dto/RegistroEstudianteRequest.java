package com.mpazpro3.backend.dto;

import com.mpazpro3.backend.entity.RolUsuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistroEstudianteRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120) String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no es valido")
        @Size(max = 180) String correo,

        @NotBlank(message = "La contrasena es obligatoria")
        @Size(min = 8, max = 72)
        String contrasena,
        RolUsuario rol,
        @Size(max = 32) String codigoInvitacion

) {
    public RegistroEstudianteRequest(String nombre, String correo, String contrasena) {
        this(nombre, correo, contrasena, null, null);
    }
}