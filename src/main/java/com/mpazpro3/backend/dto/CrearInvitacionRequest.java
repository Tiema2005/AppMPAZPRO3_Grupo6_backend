package com.mpazpro3.backend.dto;
import com.mpazpro3.backend.entity.RolUsuario;
import jakarta.validation.constraints.*;
public record CrearInvitacionRequest(@NotBlank @Email @Size(max=180) String correo,
                                      @NotNull RolUsuario rol) {}
