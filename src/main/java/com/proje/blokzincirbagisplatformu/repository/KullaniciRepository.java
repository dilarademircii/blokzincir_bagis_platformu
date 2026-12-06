
package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface KullaniciRepository extends JpaRepository<Kullanici, Long> {

    // EMAIL KONTROLÜ
    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "kurum")
    Optional<Kullanici> findByEmailIgnoreCase(String email);


    // HESAP DURUMUNA GÖRE KULLANICILAR
    @EntityGraph(attributePaths = "kurum")
    Page<Kullanici> findByHesapDurumu(
            HesapDurumu hesapDurumu,
            Pageable pageable
    );


    // ROLE GÖRE KULLANICILAR
    @Query(
            value = """
                SELECT k FROM Kullanici k
                LEFT JOIN FETCH k.kurum
                WHERE k.rol = :rol
                """,
            countQuery = """
                SELECT COUNT(k) FROM Kullanici k
                WHERE k.rol = :rol
                """
    )
    Page<Kullanici> findByRol(
            @Param("rol") KullaniciRol rol,
            Pageable pageable
    );


    // KURUMA GÖRE KULLANICILAR
    @Query(
            value = """
                SELECT k FROM Kullanici k
                LEFT JOIN FETCH k.kurum
                WHERE k.kurum.id = :kurumId
                """,
            countQuery = """
                SELECT COUNT(k) FROM Kullanici k
                WHERE k.kurum.id = :kurumId
                """
    )
    Page<Kullanici> findByKurum_Id(
            @Param("kurumId") Long kurumId,
            Pageable pageable
    );


    // KURUM VE HESAP DURUMUNA GÖRE KULLANICILAR
    @Query(
            value = """
                SELECT k FROM Kullanici k
                LEFT JOIN FETCH k.kurum
                WHERE k.kurum.id = :kurumId
                  AND k.hesapDurumu = :hesapDurumu
                """,
            countQuery = """
                SELECT COUNT(k) FROM Kullanici k
                WHERE k.kurum.id = :kurumId
                  AND k.hesapDurumu = :hesapDurumu
                """
    )
    Page<Kullanici> findByKurum_IdAndHesapDurumu(
            @Param("kurumId") Long kurumId,
            @Param("hesapDurumu") HesapDurumu hesapDurumu,
            Pageable pageable
    );


    // KURUM VE ROLE GÖRE KULLANICILAR
    @EntityGraph(attributePaths = "kurum")
    List<Kullanici> findByKurum_IdAndRol(
            Long kurumId,
            KullaniciRol rol
    );


    // ROLE VE HESAP DURUMUNA GÖRE KULLANICILAR
    @EntityGraph(attributePaths = "kurum")
    List<Kullanici> findAllByRolAndHesapDurumu(
            KullaniciRol rol,
            HesapDurumu hesapDurumu
    );


    // KULLANICI ARAMA
    @Query(
            value = """
                SELECT k FROM Kullanici k
                LEFT JOIN FETCH k.kurum
                WHERE LOWER(k.ad) LIKE LOWER(CONCAT('%', :arama, '%'))
                   OR LOWER(k.soyad) LIKE LOWER(CONCAT('%', :arama, '%'))
                   OR LOWER(k.email) LIKE LOWER(CONCAT('%', :arama, '%'))
                """,
            countQuery = """
                SELECT COUNT(k) FROM Kullanici k
                WHERE LOWER(k.ad) LIKE LOWER(CONCAT('%', :arama, '%'))
                   OR LOWER(k.soyad) LIKE LOWER(CONCAT('%', :arama, '%'))
                   OR LOWER(k.email) LIKE LOWER(CONCAT('%', :arama, '%'))
                """
    )
    Page<Kullanici> kullaniciAra(
            @Param("arama") String arama,
            Pageable pageable
    );


    // TARİH ARALIĞINA GÖRE KULLANICILAR
    @EntityGraph(attributePaths = "kurum")
    List<Kullanici> findByOlusturmaTarihiBetween(
            LocalDateTime baslangic,
            LocalDateTime bitis
    );


    // KURUMU OLMAYAN KULLANICILAR
    Page<Kullanici> findByKurumIsNull(Pageable pageable);


    // KURUM VE ROLE GÖRE KULLANICI SAYISI
    long countByKurum_IdAndRol(
            Long kurumId,
            KullaniciRol rol
    );


    // KURUM VE HESAP DURUMUNA GÖRE KULLANICI SAYISI
    long countByKurum_IdAndHesapDurumu(
            Long kurumId,
            HesapDurumu hesapDurumu
    );


    // TÜM KULLANICILARI KURUMLARIYLA GETİR
    @Query("""
        SELECT k FROM Kullanici k
        LEFT JOIN FETCH k.kurum
        """)
    List<Kullanici> tumKullanicilariKurumlariylaGetir();


    // ID'YE GÖRE KULLANICIYI KURUMUYLA GETİR
    @Query("""
        SELECT k FROM Kullanici k
        LEFT JOIN FETCH k.kurum
        WHERE k.id = :id
        """)
    Optional<Kullanici> idIleKurumuylaGetir(
            @Param("id") Long id
    );
}
