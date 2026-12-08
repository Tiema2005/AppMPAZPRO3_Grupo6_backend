package com.mpazpro3.backend.repository;

import com.mpazpro3.backend.entity.Estudiante;
import com.mpazpro3.backend.entity.RolUsuario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EstudianteRepository
        extends JpaRepository<Estudiante, Long> {

    Optional<Estudiante> findByCorreoIgnoreCase(String correo);

    List<Estudiante> findByRol(RolUsuario rol);

    List<Estudiante> findByRolAndCurso(RolUsuario rol, String curso);

    List<Estudiante> findByRolAndApoderadoId(RolUsuario rol, Long apoderadoId);

    boolean existsByApoderadoId(Long apoderadoId);
}