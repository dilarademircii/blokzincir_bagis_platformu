package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.AdminBootstrapState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AdminBootstrapStateRepository
        extends JpaRepository<AdminBootstrapState, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM AdminBootstrapState s
            WHERE s.id = 1
            """)
    Optional<AdminBootstrapState> findSingletonForUpdate();
}
