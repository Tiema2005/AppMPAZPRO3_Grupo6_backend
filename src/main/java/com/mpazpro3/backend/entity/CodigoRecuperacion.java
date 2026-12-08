package com.mpazpro3.backend.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "codigo_recuperacion")
public class CodigoRecuperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estudiante_id", nullable = false, unique = true)
    private Long estudianteId;

    @Column(name = "codigo_hash", nullable = false, unique = true, length = 64)
    private String codigoHash;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "vence_en", nullable = false)
    private Instant venceEn;

    protected CodigoRecuperacion() { }

    public CodigoRecuperacion(Long estudianteId) {
        this.estudianteId = estudianteId;
    }

    public Long getEstudianteId() { return estudianteId; }
    public String getCodigoHash() { return codigoHash; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getVenceEn() { return venceEn; }

    public void actualizar(String hash, Instant creacion, Instant vencimiento) {
        this.codigoHash = hash;
        this.creadoEn = creacion;
        this.venceEn = vencimiento;
    }
}
