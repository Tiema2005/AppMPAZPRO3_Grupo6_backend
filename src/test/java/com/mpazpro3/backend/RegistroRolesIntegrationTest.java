package com.mpazpro3.backend;

import com.mpazpro3.backend.entity.Estudiante;
import com.mpazpro3.backend.entity.RolUsuario;
import com.mpazpro3.backend.repository.EstudianteRepository;
import com.mpazpro3.backend.repository.InvitacionRegistroRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import java.util.UUID;
import java.time.Instant;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:mpazregistro;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never",
    "spring.mail.test-connection=false", "MPAZ_MAIL_FROM=mpaz@example.test"
})
@AutoConfigureMockMvc
class RegistroRolesIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired EstudianteRepository usuarios;
    @Autowired InvitacionRegistroRepository invitaciones;
    @MockitoBean JavaMailSender correo;
    private static final String CLAVE = "PruebaRegistro123!";
    private String email() { return UUID.randomUUID() + "@example.test"; }
    private String datos(String email, String rol, String codigo) {
        return "{\"nombre\":\"Cuenta prueba\",\"correo\":\"" + email + "\",\"contrasena\":\"" + CLAVE + "\""
            + (rol == null ? "" : ",\"rol\":\"" + rol + "\"")
            + (codigo == null ? "" : ",\"codigoInvitacion\":\"" + codigo + "\"") + "}";
    }
    private MockHttpSession sesion(RolUsuario rol) throws Exception {
        String email = email();
        Estudiante e = new Estudiante("Cuenta prueba", email, "3° Básico");
        e.setRol(rol); e.setPasswordHash(new BCryptPasswordEncoder().encode(CLAVE));
        usuarios.saveAndFlush(e);
        return (MockHttpSession) mvc.perform(post("/api/estudiantes/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"" + email + "\",\"contrasena\":\"" + CLAVE + "\"}"))
            .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
    private ResultActions registrar(String email, String rol, String codigo) throws Exception {
        return mvc.perform(post("/api/estudiantes/registro").contentType(MediaType.APPLICATION_JSON)
            .content(datos(email, rol, codigo)));
    }
    private String invitar(MockHttpSession sesion, String email, String rol) throws Exception {
        String json = mvc.perform(post("/api/roles/invitaciones").session(sesion)
            .contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"" + email + "\",\"rol\":\"" + rol + "\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var m = Pattern.compile("[a-f0-9]{32}").matcher(json);
        assertTrue(m.find()); return m.group();
    }
    @Test void registroAnteriorSigueSiendoEstudiante() throws Exception {
        registrar(email(), null, null).andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("ESTUDIANTE"));
    }
    @Test void registroPrivilegiadoSinCodigoNoCreaCuenta() throws Exception {
        for (String rol : new String[]{"ADMINISTRADOR", "DOCENTE", "APODERADO"}) {
            String e = email(); registrar(e, rol, null).andExpect(status().isForbidden());
            assertTrue(usuarios.findByCorreoIgnoreCase(e).isEmpty());
        }
    }
    @Test void soloAdminPuedeCrearUsuariosEInvitaciones() throws Exception {
        String e = email();
        mvc.perform(post("/api/roles/usuarios").contentType(MediaType.APPLICATION_JSON).content(datos(e, "ADMINISTRADOR", null)))
            .andExpect(status().isUnauthorized());
        MockHttpSession estudiante = sesion(RolUsuario.ESTUDIANTE);
        mvc.perform(post("/api/roles/usuarios").session(estudiante).contentType(MediaType.APPLICATION_JSON).content(datos(e, "ADMINISTRADOR", null)))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/roles/invitaciones").session(estudiante).contentType(MediaType.APPLICATION_JSON)
            .content("{\"correo\":\"" + e + "\",\"rol\":\"DOCENTE\"}")) .andExpect(status().isForbidden());
        assertTrue(usuarios.findByCorreoIgnoreCase(e).isEmpty());
    }
    @Test void adminCreaCuatroRolesSinCambiarSesion() throws Exception {
        MockHttpSession admin = sesion(RolUsuario.ADMINISTRADOR);
        for (RolUsuario rol : RolUsuario.values()) {
            String e = email();
            mvc.perform(post("/api/roles/usuarios").session(admin).contentType(MediaType.APPLICATION_JSON).content(datos(e, rol.name(), null)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value(rol.name()));
            var guardado = usuarios.findByCorreoIgnoreCase(e).orElseThrow();
            assertEquals(rol, guardado.getRol());
            assertTrue(new BCryptPasswordEncoder().matches(CLAVE, guardado.getPasswordHash()));
        }
        mvc.perform(get("/api/roles/yo").session(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("ADMINISTRADOR"));
    }
    @Test void invitacionVinculadaAlCorreoRolYDeUnSoloUso() throws Exception {
        MockHttpSession admin = sesion(RolUsuario.ADMINISTRADOR);
        String e = email(); String codigo = invitar(admin, e, "DOCENTE");
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.UTF_8)));
        assertTrue(invitaciones.existsById(hash)); assertFalse(invitaciones.existsById(codigo));
        registrar(email(), "DOCENTE", codigo).andExpect(status().isForbidden());
        registrar(e, "ADMINISTRADOR", codigo).andExpect(status().isForbidden());
        registrar(e, "DOCENTE", codigo).andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("DOCENTE"));
        assertFalse(invitaciones.existsById(hash));
        registrar(e, "DOCENTE", codigo).andExpect(status().isForbidden());
    }
    @Test void invitacionVencidaNoCreaCuenta() throws Exception {
        MockHttpSession admin = sesion(RolUsuario.ADMINISTRADOR);
        String e = email(); String codigo = invitar(admin, e, "APODERADO");
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.UTF_8)));
        var anterior = invitaciones.findById(hash).orElseThrow();
        invitaciones.saveAndFlush(new com.mpazpro3.backend.entity.InvitacionRegistro(hash,e,RolUsuario.APODERADO,anterior.getCreadorId(),Instant.now().minusSeconds(1)));
        registrar(e, "APODERADO", codigo).andExpect(status().isForbidden());
        assertTrue(usuarios.findByCorreoIgnoreCase(e).isEmpty());
    }
}
