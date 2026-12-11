package com.mpazpro3.backend.service;

import com.mpazpro3.backend.dto.ActualizarPerfilRequest;
import com.mpazpro3.backend.dto.EstudianteResponse;
import com.mpazpro3.backend.dto.LoginEstudianteRequest;
import com.mpazpro3.backend.dto.RegistroEstudianteRequest;
import com.mpazpro3.backend.entity.Estudiante;
import com.mpazpro3.backend.repository.EstudianteRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.HexFormat;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import com.mpazpro3.backend.entity.RolUsuario;
import com.mpazpro3.backend.entity.InvitacionRegistro;
import com.mpazpro3.backend.repository.InvitacionRegistroRepository;
import com.mpazpro3.backend.dto.CrearInvitacionRequest;
import com.mpazpro3.backend.dto.InvitacionRegistroResponse;

@Service
public class EstudianteService {

    private final EstudianteRepository repositorio;

    private final BCryptPasswordEncoder encoder =
            new BCryptPasswordEncoder();

    private final InvitacionRegistroRepository invitaciones;
    private final SecureRandom aleatorio = new SecureRandom();

    public EstudianteService(EstudianteRepository repositorio, InvitacionRegistroRepository invitaciones) {
        this.repositorio = repositorio;
        this.invitaciones = invitaciones;
    }

    private String normalizar(String correo) {
        return correo.trim().toLowerCase(Locale.ROOT);
    }

    private static String hashCodigo(String codigo) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private void exigirAdmin(Long id) {
        if (id == null || repositorio.findById(id)
                .filter(e -> e.getRol() == RolUsuario.ADMINISTRADOR).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere rol ADMINISTRADOR");
        }
    }

    @Transactional
    public InvitacionRegistroResponse crearInvitacion(Long administradorId, CrearInvitacionRequest datos) {
        exigirAdmin(administradorId);
        if (datos.rol() == null || datos.rol() == RolUsuario.ESTUDIANTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estudiante no requiere invitacion");
        }
        String correo = normalizar(datos.correo());
        if (repositorio.findByCorreoIgnoreCase(correo).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya esta registrado");
        }
        byte[] bytes = new byte[16];
        aleatorio.nextBytes(bytes);
        String codigo = HexFormat.of().formatHex(bytes);
        Instant vence = Instant.now().plusSeconds(1800);
        invitaciones.saveAndFlush(new InvitacionRegistro(hashCodigo(codigo), correo, datos.rol(), administradorId, vence));
        return new InvitacionRegistroResponse(codigo, correo, datos.rol(), vence);
    }

    @Transactional
    public EstudianteResponse crearPorAdministrador(Long administradorId, RegistroEstudianteRequest datos) {
        exigirAdmin(administradorId);
        if (datos.rol() == null || datos.codigoInvitacion() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona un rol sin codigo de invitacion");
        }
        return guardarCuenta(datos, datos.rol());
    }


    @Transactional
    public EstudianteResponse registrar(
            RegistroEstudianteRequest datos
    ) {

        RolUsuario rol = datos.rol() == null ? RolUsuario.ESTUDIANTE : datos.rol();
        if (rol == RolUsuario.ESTUDIANTE) {
            if (datos.codigoInvitacion() != null && !datos.codigoInvitacion().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estudiante no requiere invitacion");
            }
            return guardarCuenta(datos, rol);
        }
        String codigo = datos.codigoInvitacion();
        if (codigo == null || !codigo.matches("[a-fA-F0-9]{32}")) throw invitacionInvalida();
        InvitacionRegistro invitacion = invitaciones.bloquear(hashCodigo(codigo.toLowerCase(Locale.ROOT)))
                .orElseThrow(this::invitacionInvalida);
        if (invitacion.getRol() != rol || !invitacion.getCorreo().equals(normalizar(datos.correo()))
                || !invitacion.getVenceEn().isAfter(Instant.now())
                || repositorio.findById(invitacion.getCreadorId())
                    .filter(e -> e.getRol() == RolUsuario.ADMINISTRADOR).isEmpty()) {
            throw invitacionInvalida();
        }
        EstudianteResponse respuesta = guardarCuenta(datos, rol);
        // La creacion y el consumo quedan dentro de una sola transaccion.
        invitaciones.delete(invitacion);
        return respuesta;
    }

    private ResponseStatusException invitacionInvalida() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Invitacion invalida, vencida o no autorizada");
    }

    private EstudianteResponse guardarCuenta(RegistroEstudianteRequest datos, RolUsuario rol) {
        String correo = normalizar(datos.correo());
        if (datos.contrasena().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contrasena supera 72 bytes");
        }
        if (repositorio.findByCorreoIgnoreCase(correo).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El correo ya esta registrado"
            );
        }

        Estudiante estudiante = new Estudiante(
                datos.nombre().trim(),
                correo,
                "3° Básico"
        );

        estudiante.setRol(rol);
        estudiante.setPasswordHash(
                encoder.encode(datos.contrasena())
        );

        try {
            Estudiante guardado =
                    repositorio.saveAndFlush(estudiante);

            return convertirRespuesta(guardado);

        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se pudo registrar al estudiante"
            );
        }
    }

    @Transactional(readOnly = true)
    public EstudianteResponse iniciarSesion(LoginEstudianteRequest datos) {
        return iniciarSesionConHuella(datos).estudiante();
    }

    @Transactional(readOnly = true)
    public SesionAutenticada iniciarSesionConHuella(LoginEstudianteRequest datos) {

        String correo = datos.correo()
                .trim()
                .toLowerCase(Locale.ROOT);

        Estudiante estudiante = repositorio
                .findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Correo o contrasena incorrectos"
                ));

        String hash = estudiante.getPasswordHash();

        if (hash == null ||
                !encoder.matches(datos.contrasena(), hash)) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Correo o contrasena incorrectos"
            );
        }

        return new SesionAutenticada(convertirRespuesta(estudiante), com.mpazpro3.backend.security.HuellaSesion.de(hash));
    }


    @Transactional(readOnly = true)
    public EstudianteResponse obtenerPerfil(Long id) {

        Estudiante estudiante = repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Estudiante no encontrado"
                ));

        return convertirRespuesta(estudiante);
    }

    @Transactional
    public EstudianteResponse actualizarPerfil(
            Long id,
            ActualizarPerfilRequest datos
    ) {
        Estudiante estudiante = repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Estudiante no encontrado"
                ));

        String nombre = datos.nombre().trim();
        if (nombre.isEmpty() || nombre.length() > 120) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre debe tener entre 1 y 120 caracteres"
            );
        }

        // No modifica correo, curso, rol, contrasena ni propietario de datos.
        estudiante.setNombre(nombre);
        return convertirRespuesta(repositorio.save(estudiante));
    }

    private EstudianteResponse convertirRespuesta(
            Estudiante estudiante
    ) {
        return new EstudianteResponse(
                estudiante.getId(),
                estudiante.getNombre(),
                estudiante.getCorreo(),
                estudiante.getCurso(),
                estudiante.getRol() == null ? "ESTUDIANTE" : estudiante.getRol().name()
        );
    }
}