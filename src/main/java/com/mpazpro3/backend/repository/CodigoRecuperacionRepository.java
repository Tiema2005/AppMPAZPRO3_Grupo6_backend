package com.mpazpro3.backend.repository;

import com.mpazpro3.backend.entity.CodigoRecuperacion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface CodigoRecuperacionRepository extends JpaRepository<CodigoRecuperacion, Long> {
    Optional<CodigoRecuperacion> findByEstudianteId(Long estudianteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CodigoRecuperacion c where c.codigoHash = :hash")
    Optional<CodigoRecuperacion> buscarPorHashParaActualizar(@Param("hash") String hash);
}
