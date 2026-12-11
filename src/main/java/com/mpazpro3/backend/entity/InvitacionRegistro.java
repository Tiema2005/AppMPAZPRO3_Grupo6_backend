package com.mpazpro3.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "invitacion_registro")
public class InvitacionRegistro {
    @Id
    @Column(name = "codigo_hash", length = 64)
    private String codigoHash;
    @Column(nullable = false, length = 180)
    private String correo;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private RolUsuario rol;
    @Column(name = "creador_id", nullable = false)
    private Long creadorId;
    @Column(name = "vence_en", nullable = false)
    private Instant venceEn;
    protected InvitacionRegistro() {}
    public InvitacionRegistro(String codigoHash, String correo, RolUsuario rol, Long creadorId, Instant venceEn) {
        this.codigoHash = codigoHash;
        this.correo = correo;
        this.rol = rol;
        this.creadorId = creadorId;
        this.venceEn = venceEn;
    }
    public String getCorreo() { return correo; }
    public RolUsuario getRol() { return rol; }
    public Long getCreadorId() { return creadorId; }
    public Instant getVenceEn() { return venceEn; }
}
