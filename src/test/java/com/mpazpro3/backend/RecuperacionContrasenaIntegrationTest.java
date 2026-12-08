package com.mpazpro3.backend;

import com.mpazpro3.backend.entity.CodigoRecuperacion;
import com.mpazpro3.backend.repository.CodigoRecuperacionRepository;
import com.mpazpro3.backend.repository.EstudianteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:mpazrecuperacion;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.sql.init.mode=never",
    "spring.mail.test-connection=false",
    "MPAZ_MAIL_FROM=mpaz@example.test"
})
@AutoConfigureMockMvc
class RecuperacionContrasenaIntegrationTest {
    private static final String BASE = "/api/estudiantes/recuperacion";
    private static final String ANTERIOR = "Anterior123!";
    private static final String NUEVA = "NuevaClave456!";
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EstudianteRepository estudiantes;
    @Autowired CodigoRecuperacionRepository codigos;
    @MockitoBean JavaMailSender correo;

    private String direccion;
    private Long id;

    @BeforeEach
    void crearCuenta() {
        direccion = UUID.randomUUID() + "@example.test";
        jdbc.update("insert into estudiantes (nombre, correo, curso, password_hash, rol) " +
            "values (?, ?, ?, ?, 'ESTUDIANTE')", "Estudiante de prueba", direccion,
            "3 Basico", encoder.encode(ANTERIOR));
        id = estudiantes.findByCorreoIgnoreCase(direccion).orElseThrow().getId();
    }

    private void solicitar(String email) throws Exception {
        mvc.perform(post(BASE + "/solicitar").contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"" + email + "\"}"))
            .andExpect(status().isAccepted()).andExpect(content().string(""));
    }

    private String codigoEnCorreo() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(captor.capture());
        SimpleMailMessage mensaje = captor.getValue();
        assertArrayEquals(new String[]{direccion}, mensaje.getTo());
        var match = Pattern.compile("[A-HJ-NP-Z2-9]{12}").matcher(mensaje.getText());
        assertTrue(match.find());
        return match.group();
    }

    private void confirmar(String codigo, int esperado) throws Exception {
        mvc.perform(post(BASE + "/confirmar").contentType(MediaType.APPLICATION_JSON)
            .content("{\"codigo\":\"" + codigo + "\",\"nuevaContrasena\":\"" + NUEVA + "\"}"))
            .andExpect(status().is(esperado));
    }

    private String hashActual() {
        return jdbc.queryForObject("select password_hash from estudiantes where id = ?", String.class, id);
    }

    @Test
    void solicitudGeneraHashYVencimientoSinExponerCodigoPorHttp() throws Exception {
        solicitar(direccion);
        String codigo = codigoEnCorreo();
        CodigoRecuperacion guardado = codigos.findByEstudianteId(id).orElseThrow();
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(codigo.getBytes(StandardCharsets.UTF_8)));
        assertEquals(hash, guardado.getCodigoHash());
        assertNotEquals(codigo, guardado.getCodigoHash());
        assertEquals(600L, java.time.Duration.between(guardado.getCreadoEn(), guardado.getVenceEn()).getSeconds());
    }

    @Test
    void confirmacionCambiaContrasenaYRechazaReutilizacion() throws Exception {
        solicitar(direccion);
        String codigo = codigoEnCorreo();
        confirmar(codigo, 204);
        assertTrue(encoder.matches(NUEVA, hashActual()));
        assertFalse(encoder.matches(ANTERIOR, hashActual()));
        assertTrue(codigos.findByEstudianteId(id).isEmpty());
        confirmar(codigo, 400);
    }

    @Test
    void codigoVencidoNoCambiaContrasena() throws Exception {
        solicitar(direccion);
        String codigo = codigoEnCorreo();
        CodigoRecuperacion registro = codigos.findByEstudianteId(id).orElseThrow();
        Instant pasado = Instant.now().minusSeconds(1);
        registro.actualizar(registro.getCodigoHash(), pasado.minusSeconds(600), pasado);
        codigos.saveAndFlush(registro);
        confirmar(codigo, 400);
        assertTrue(encoder.matches(ANTERIOR, hashActual()));
    }

    @Test
    void codigoInvalidoNoCambiaContrasena() throws Exception {
        confirmar("000000000000", 400);
        assertTrue(encoder.matches(ANTERIOR, hashActual()));
    }

    @Test
    void cuentaInexistenteTieneMismaRespuestaSinEnviarCorreo() throws Exception {
        solicitar("no-existe-" + UUID.randomUUID() + "@example.test");
        verifyNoInteractions(correo);
    }

    @Test
    void solicitudesRepetidasNoReenvianDuranteNoventaSegundos() throws Exception {
        solicitar(direccion);
        String hash = codigos.findByEstudianteId(id).orElseThrow().getCodigoHash();
        solicitar(direccion);
        verify(correo, times(1)).send(any(SimpleMailMessage.class));
        assertEquals(hash, codigos.findByEstudianteId(id).orElseThrow().getCodigoHash());
    }

    private org.springframework.mock.web.MockHttpSession loginSesion(String email, String clave) throws Exception {
        var resultado = mvc.perform(post("/api/estudiantes/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + email + "\",\"contrasena\":\"" + clave + "\"}"))
            .andExpect(status().isOk()).andReturn();
        return (org.springframework.mock.web.MockHttpSession) resultado.getRequest().getSession(false);
    }

    @Test
    void recuperarRevocaSesionesDeDosDispositivosSinAfectarOtraCuenta() throws Exception {
        var primera = loginSesion(direccion, ANTERIOR);
        var segunda = loginSesion(direccion, ANTERIOR);
        String otraDireccion = UUID.randomUUID() + "@example.test";
        jdbc.update("insert into estudiantes (nombre, correo, curso, password_hash, rol) " +
            "values (?, ?, ?, ?, 'ESTUDIANTE')", "Otra cuenta", otraDireccion,
            "3 Basico", encoder.encode(ANTERIOR));
        var otraSesion = loginSesion(otraDireccion, ANTERIOR);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/estudiantes/perfil").session(primera)).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/roles/yo").session(segunda)).andExpect(status().isOk());
        solicitar(direccion);
        confirmar(codigoEnCorreo(), 204);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/estudiantes/perfil").session(primera)).andExpect(status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/roles/yo").session(segunda)).andExpect(status().isUnauthorized());
        assertTrue(primera.isInvalid());
        assertTrue(segunda.isInvalid());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/estudiantes/perfil").session(otraSesion)).andExpect(status().isOk());
        mvc.perform(post("/api/estudiantes/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"" + direccion + "\",\"contrasena\":\"" + ANTERIOR + "\"}"))
            .andExpect(status().isUnauthorized());
        var nuevaSesion = loginSesion(direccion, NUEVA);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/metas").session(nuevaSesion)).andExpect(status().isOk());
    }

    @Test
    void sesionAnteriorAlDespliegueSinHuellaEsRechazada() throws Exception {
        var sesion = new org.springframework.mock.web.MockHttpSession();
        sesion.setAttribute("estudianteId", id);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
            .get("/api/progreso").session(sesion)).andExpect(status().isUnauthorized());
        assertTrue(sesion.isInvalid());
    }

}
