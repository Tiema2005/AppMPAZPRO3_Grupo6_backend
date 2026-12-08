package com.mpazpro3.backend.service;

import com.mpazpro3.backend.entity.CodigoRecuperacion;
import com.mpazpro3.backend.entity.Estudiante;
import com.mpazpro3.backend.repository.CodigoRecuperacionRepository;
import com.mpazpro3.backend.repository.EstudianteRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class RecuperacionContrasenaService {

    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom AZAR = new SecureRandom();
    private final EstudianteRepository estudiantes;
    private final CodigoRecuperacionRepository codigos;
    private final ObjectProvider<JavaMailSender> proveedoresCorreo;
    private final String correoRemitente;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public RecuperacionContrasenaService(
            EstudianteRepository estudiantes,
            CodigoRecuperacionRepository codigos,
            ObjectProvider<JavaMailSender> proveedoresCorreo,
            @Value("${MPAZ_MAIL_FROM:}") String correoRemitente) {
        this.estudiantes = estudiantes;
        this.codigos = codigos;
        this.proveedoresCorreo = proveedoresCorreo;
        this.correoRemitente = correoRemitente;
    }

    @Transactional
    public void solicitar(String correoIngresado) {
        JavaMailSender remitente = proveedoresCorreo.getIfAvailable();
        if (remitente == null || correoRemitente.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El correo de recuperacion aun no esta configurado");
        }

        String correo = correoIngresado.trim().toLowerCase(Locale.ROOT);
        var cuenta = estudiantes.findByCorreoIgnoreCase(correo);
        // Misma respuesta HTTP para cuentas existentes e inexistentes.
        if (cuenta.isEmpty()) return;

        Estudiante estudiante = cuenta.get();
        Instant ahora = Instant.now();
        CodigoRecuperacion registro = codigos.findByEstudianteId(estudiante.getId())
                .orElseGet(() -> new CodigoRecuperacion(estudiante.getId()));

        // Una solicitud cada 90 segundos por cuenta.
        if (registro.getCreadoEn() != null &&
                registro.getCreadoEn().isAfter(ahora.minus(90, ChronoUnit.SECONDS))) {
            return;
        }

        String codigo = generarCodigo();
        registro.actualizar(sha256(codigo), ahora, ahora.plus(10, ChronoUnit.MINUTES));
        codigos.saveAndFlush(registro);

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(correoRemitente);
        mensaje.setTo(estudiante.getCorreo());
        mensaje.setSubject("MPAZ PRO 3 - Recuperar contrasena");
        mensaje.setText("Tu codigo de recuperacion es: " + codigo + "\n\n"
                + "Vence en 10 minutos y solo se puede utilizar una vez.\n"
                + "Si no solicitaste este cambio, ignora este correo.");
        try {
            remitente.send(mensaje);
        } catch (MailException ex) {
            // No entregar ni registrar el codigo; la transaccion se revierte.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No fue posible enviar el correo de recuperacion");
        }
    }

    @Transactional
    public void confirmar(String codigoIngresado, String nuevaContrasena) {
        String codigo = codigoIngresado.trim().toUpperCase(Locale.ROOT);
        if (codigo.length() != 12 || !codigo.matches("[A-HJ-NP-Z2-9]{12}")) {
            throw codigoInvalido();
        }

        CodigoRecuperacion registro = codigos
                .buscarPorHashParaActualizar(sha256(codigo))
                .orElseThrow(RecuperacionContrasenaService::codigoInvalido);

        if (!registro.getVenceEn().isAfter(Instant.now())) {
            throw codigoInvalido();
        }

        Estudiante estudiante = estudiantes.findById(registro.getEstudianteId())
                .orElseThrow(RecuperacionContrasenaService::codigoInvalido);

        estudiante.setPasswordHash(encoder.encode(nuevaContrasena));
        estudiantes.save(estudiante);
        codigos.delete(registro);
        codigos.flush();
    }

    private static String generarCodigo() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }

    private static String sha256(String valor) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private static ResponseStatusException codigoInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Codigo invalido o vencido");
    }
}
