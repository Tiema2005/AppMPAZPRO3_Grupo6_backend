package com.mpazpro3.backend.dto;

import com.mpazpro3.backend.entity.RolUsuario;
import jakarta.validation.constraints.NotNull;

public record ModificarRolRequest(@NotNull RolUsuario rol) {
}
