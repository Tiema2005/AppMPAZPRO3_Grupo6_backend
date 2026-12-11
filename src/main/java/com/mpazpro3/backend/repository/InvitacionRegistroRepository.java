package com.mpazpro3.backend.repository;

import com.mpazpro3.backend.entity.InvitacionRegistro;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface InvitacionRegistroRepository extends JpaRepository<InvitacionRegistro, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InvitacionRegistro i where i.codigoHash = :hash")
    Optional<InvitacionRegistro> bloquear(@Param("hash") String hash);
}
