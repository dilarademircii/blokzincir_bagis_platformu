
package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.dto.response.BagisRaporSatiri;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BagisRepository extends JpaRepository<Bagis, Long> {

    // ID ile bağış getir
    @Override
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Optional<Bagis> findById(Long id);

    // Blockchain doğrulaması sırasında bağış kaydını kilitleyerek getir.
    // Aynı bağışın eş zamanlı olarak birden fazla kez işlenmesini önler.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    @Query("SELECT b FROM Bagis b WHERE b.id = :bagisId")
    Optional<Bagis> findByIdForUpdate(@Param("bagisId") Long bagisId);

    // Kullanıcının yaptığı bağışları listeleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByBagisci_Id(Long bagisciId, Pageable pageable);

    // Kampanyaya ait bağışları listeleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByKampanya_Id(Long kampanyaId, Pageable pageable);

    // Bağış durumuna göre listeleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByDurum(BagisDurumu durum, Pageable pageable);

    // Kullanıcı ve bağış durumuna göre filtreleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByBagisci_IdAndDurum(
            Long bagisciId,
            BagisDurumu durum,
            Pageable pageable);

    // Kampanya ve bağış durumuna göre filtreleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    List<Bagis> findByKampanya_IdAndDurum(
            Long kampanyaId,
            BagisDurumu durum);

    // Belirli cüzdandan yapılan bağışlar
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByCuzdan_Id(Long cuzdanId, Pageable pageable);

    // Tarih aralığına göre bağışları listeleme
    @EntityGraph(attributePaths = {"kampanya", "bagisci", "cuzdan"})
    Page<Bagis> findByOlusturmaTarihiBetween(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable);

    // Kullanıcının toplam bağış tutarı
    @Query("""
        SELECT COALESCE(SUM(b.tutar), 0)
        FROM Bagis b
        WHERE b.bagisci.id = :bagisciId
          AND b.durum = :durum
        """)
    BigDecimal toplamBagisTutariGetir(
            @Param("bagisciId") Long bagisciId,
            @Param("durum") BagisDurumu durum);

    // Kampanyanın belirli durumdaki toplam bağış tutarı
    @Query("""
        SELECT COALESCE(SUM(b.tutar), 0)
        FROM Bagis b
        WHERE b.kampanya.id = :kampanyaId
          AND b.durum = :durum
        """)
    BigDecimal kampanyaBagisTutariGetir(
            @Param("kampanyaId") Long kampanyaId,
            @Param("durum") BagisDurumu durum);

    // Bağışın blockchain işlemi var mı?
    @Query("""
        SELECT CASE
            WHEN COUNT(bi) > 0 THEN true
            ELSE false
        END
        FROM BlockchainIslem bi
        WHERE bi.bagis.id = :bagisId
        """)
    boolean blockchainIslemiVarMi(@Param("bagisId") Long bagisId);

    // Kullanıcının belirli kampanyaya bağış yapıp yapmadığı
    boolean existsByBagisci_IdAndKampanya_Id(
            Long bagisciId,
            Long kampanyaId);

    // Belirli kampanyadaki bağış sayısı
    long countByKampanya_Id(Long kampanyaId);

    // Belirli kullanıcının bağış sayısı
    long countByBagisci_Id(Long bagisciId);

    @Query("""
        SELECT new com.proje.blokzincirbagisplatformu.dto.response.BagisRaporSatiri(
            b.paraBirimi,
            COALESCE(SUM(CASE WHEN b.durum = :basarili THEN b.tutar ELSE 0 END), 0),
            SUM(CASE WHEN b.durum = :basarili THEN 1L ELSE 0L END),
            SUM(CASE WHEN b.durum = :basarisiz OR b.durum = :iptal THEN 1L ELSE 0L END),
            SUM(CASE WHEN b.durum = :beklemede THEN 1L ELSE 0L END)
        )
        FROM Bagis b
        WHERE (:bagisciId IS NULL OR b.bagisci.id = :bagisciId)
          AND (:kurumId IS NULL OR b.kampanya.kurum.id = :kurumId)
          AND (:kampanyaId IS NULL OR b.kampanya.id = :kampanyaId)
          AND b.olusturmaTarihi >= COALESCE(
              :baslangic, b.olusturmaTarihi)
          AND b.olusturmaTarihi <= COALESCE(
              :bitis, b.olusturmaTarihi)
        GROUP BY b.paraBirimi
        """)
    List<BagisRaporSatiri> raporOzetiniGetir(
            @Param("bagisciId") Long bagisciId,
            @Param("kurumId") Long kurumId,
            @Param("kampanyaId") Long kampanyaId,
            @Param("baslangic") LocalDateTime baslangic,
            @Param("bitis") LocalDateTime bitis,
            @Param("basarili") BagisDurumu basarili,
            @Param("basarisiz") BagisDurumu basarisiz,
            @Param("iptal") BagisDurumu iptal,
            @Param("beklemede") BagisDurumu beklemede);
}
