package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface KurumBasvurusuRepository
        extends JpaRepository<KurumBasvurusu, Long> {

    @EntityGraph(attributePaths = "basvuran")
    Page<KurumBasvurusu> findByDurum(
            KurumBasvuruDurumu durum,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "basvuran")
    Page<KurumBasvurusu> findByBasvuran_Id(
            Long basvuranId,
            Pageable pageable
    );

    boolean existsByBasvuran_IdAndDurum(
            Long basvuranId,
            KurumBasvuruDurumu durum
    );

    boolean existsByVergiNumarasiAndDurum(
            String vergiNumarasi,
            KurumBasvuruDurumu durum
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "basvuran")
    @Query("SELECT b FROM KurumBasvurusu b WHERE b.id = :id")
    Optional<KurumBasvurusu> findByIdForUpdate(@Param("id") Long id);
}
