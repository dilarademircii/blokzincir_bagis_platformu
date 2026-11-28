package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.KurumBasvuruBelgesi;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface KurumBasvuruBelgesiRepository
        extends JpaRepository<KurumBasvuruBelgesi, Long> {

    boolean existsByDosyaHash(String dosyaHash);

    @EntityGraph(attributePaths = {"basvuru", "yukleyen"})
    List<KurumBasvuruBelgesi> findByBasvuru_IdOrderByYuklenmeTarihiAsc(
            Long basvuruId);

    @EntityGraph(attributePaths = {"basvuru", "basvuru.basvuran", "yukleyen"})
    @Query("""
        SELECT b FROM KurumBasvuruBelgesi b
        JOIN FETCH b.basvuru basvuru
        JOIN FETCH basvuru.basvuran
        JOIN FETCH b.yukleyen
        WHERE b.id = :id
        """)
    Optional<KurumBasvuruBelgesi> findWithOwnerById(
            @Param("id") Long id);
}
