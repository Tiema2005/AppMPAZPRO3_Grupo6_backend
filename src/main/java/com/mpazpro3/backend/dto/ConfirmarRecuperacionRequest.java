package com.mpazpro3.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmarRecuperacionRequest(
        @NotBlank @Size(min = 12, max = 12) String codigo,
        @NotBlank @Size(min = 8, max = 72) String nuevaContrasena
) { }
