package com.mpazpro3.backend.dto;
import java.time.Instant;
import com.mpazpro3.backend.entity.RolUsuario;
public record InvitacionRegistroResponse(String codigo, String correo, RolUsuario rol, Instant venceEn) {}
