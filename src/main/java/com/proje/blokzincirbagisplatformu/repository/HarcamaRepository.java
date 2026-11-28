
package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.dto.response.HarcamaRaporSatiri;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

public interface HarcamaRepository extends JpaRepository<Harcama, Long> {

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.kampanya.id = :kampanyaId
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.kampanya.id = :kampanyaId
            """
    )
    Page<Harcama> findByKampanya_Id(
            @Param("kampanyaId") Long kampanyaId,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.olusturan.id = :kullaniciId
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.olusturan.id = :kullaniciId
            """
    )
    Page<Harcama> findByOlusturan_Id(
            @Param("kullaniciId") Long kullaniciId,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.tedarikci.id = :tedarikciId
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.tedarikci.id = :tedarikciId
            """
    )
    Page<Harcama> findByTedarikci_Id(
            @Param("tedarikciId") Long tedarikciId,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.durum = :durum
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.durum = :durum
            """
    )
    Page<Harcama> findByDurum(
            @Param("durum") HarcamaDurumu durum,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.kampanya.id = :kampanyaId
            AND h.durum = :durum
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.kampanya.id = :kampanyaId
            AND h.durum = :durum
            """
    )
    Page<Harcama> findByKampanya_IdAndDurum(
            @Param("kampanyaId") Long kampanyaId,
            @Param("durum") HarcamaDurumu durum,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.tutar >= :tutar
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.tutar >= :tutar
            """
    )
    Page<Harcama> findByTutarGreaterThanEqual(
            @Param("tutar") BigDecimal tutar,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.olusturmaTarihi BETWEEN :baslangic AND :bitis
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.olusturmaTarihi BETWEEN :baslangic AND :bitis
            """
    )
    Page<Harcama> findByOlusturmaTarihiBetween(
            @Param("baslangic") LocalDateTime baslangic,
            @Param("bitis") LocalDateTime bitis,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.gerceklesmeTarihi IS NOT NULL
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.gerceklesmeTarihi IS NOT NULL
            """
    )
    Page<Harcama> findByGerceklesmeTarihiIsNotNull(Pageable pageable);

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.gerceklesmeTarihi IS NULL
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.gerceklesmeTarihi IS NULL
            """
    )
    Page<Harcama> findByGerceklesmeTarihiIsNull(Pageable pageable);

    @Query("""
        SELECT COALESCE(SUM(h.tutar), 0)
        FROM Harcama h
        WHERE h.kampanya.id = :kampanyaId
        AND h.durum = :durum
        AND h.paraBirimi = :paraBirimi
        """)
    BigDecimal kampanyaToplamHarcamaTutari(
            @Param("kampanyaId") Long kampanyaId,
            @Param("durum") HarcamaDurumu durum,
            @Param("paraBirimi") String paraBirimi
    );

    @Query("""
        SELECT h FROM Harcama h
        JOIN FETCH h.kampanya
        JOIN FETCH h.olusturan
        LEFT JOIN FETCH h.tedarikci
        WHERE h.id = :harcamaId
        """)
    Optional<Harcama> harcamaDetayiniGetir(
            @Param("harcamaId") Long harcamaId
    );

    long countByKampanya_IdAndDurum(
            Long kampanyaId,
            HarcamaDurumu durum
    );

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE LOWER(h.baslik) LIKE LOWER(CONCAT('%', :arama, '%'))
            OR LOWER(h.aciklama) LIKE LOWER(CONCAT('%', :arama, '%'))
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE LOWER(h.baslik) LIKE LOWER(CONCAT('%', :arama, '%'))
            OR LOWER(h.aciklama) LIKE LOWER(CONCAT('%', :arama, '%'))
            """
    )
    Page<Harcama> harcamaAra(
            @Param("arama") String arama,
            Pageable pageable
    );

    @Query(
            value = """
            SELECT DISTINCT h FROM Harcama h
            JOIN h.kanitBelgeleri kb
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            """,
            countQuery = """
            SELECT COUNT(DISTINCT h) FROM Harcama h
            JOIN h.kanitBelgeleri kb
            """
    )
    Page<Harcama> kanitBelgeliHarcamalariGetir(Pageable pageable);

    @Query(
            value = """
            SELECT h FROM Harcama h
            JOIN FETCH h.kampanya
            JOIN FETCH h.olusturan
            LEFT JOIN FETCH h.tedarikci
            WHERE h.kanitBelgeleri IS EMPTY
            """,
            countQuery = """
            SELECT COUNT(h) FROM Harcama h
            WHERE h.kanitBelgeleri IS EMPTY
            """
    )
    Page<Harcama> kanitBelgesizHarcamalariGetir(Pageable pageable);

    // Karar öncesinde harcamayı kilitle.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT h FROM Harcama h
        WHERE h.id = :harcamaId
        """)
    Optional<Harcama> harcamayiKilitliGetir(
            @Param("harcamaId") Long harcamaId
    );

    @Query("""
        SELECT new com.proje.blokzincirbagisplatformu.dto.response.HarcamaRaporSatiri(
            h.paraBirimi,
            COALESCE(SUM(CASE WHEN h.durum = :gerceklesti THEN h.tutar ELSE 0 END), 0),
            COALESCE(SUM(CASE WHEN h.durum = :onaylandi THEN h.tutar ELSE 0 END), 0),
            COALESCE(SUM(CASE WHEN h.durum = :reddedildi THEN h.tutar ELSE 0 END), 0),
            SUM(CASE WHEN h.durum = :gerceklesti THEN 1L ELSE 0L END),
            SUM(CASE WHEN h.durum = :onaylandi THEN 1L ELSE 0L END),
            SUM(CASE WHEN h.durum = :reddedildi THEN 1L ELSE 0L END)
        )
        FROM Harcama h
        WHERE (:kurumId IS NULL OR h.kampanya.kurum.id = :kurumId)
          AND (:kampanyaId IS NULL OR h.kampanya.id = :kampanyaId)
          AND h.olusturmaTarihi >= COALESCE(
              :baslangic, h.olusturmaTarihi)
          AND h.olusturmaTarihi <= COALESCE(
              :bitis, h.olusturmaTarihi)
        GROUP BY h.paraBirimi
        """)
    java.util.List<HarcamaRaporSatiri> raporOzetiniGetir(
            @Param("kurumId") Long kurumId,
            @Param("kampanyaId") Long kampanyaId,
            @Param("baslangic") LocalDateTime baslangic,
            @Param("bitis") LocalDateTime bitis,
            @Param("gerceklesti") HarcamaDurumu gerceklesti,
            @Param("onaylandi") HarcamaDurumu onaylandi,
            @Param("reddedildi") HarcamaDurumu reddedildi);
}
