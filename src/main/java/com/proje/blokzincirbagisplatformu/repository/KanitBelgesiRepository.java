
package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.enums.BelgeTuru;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface KanitBelgesiRepository
        extends JpaRepository<KanitBelgesi, Long> {

    // 1. Dosya hash'i daha önce yüklenmiş mi?
    boolean existsByDosyaHash(String dosyaHash);

    // 2. Hash üzerinden belgeleri getir
    @Query("""
        SELECT kb FROM KanitBelgesi kb
        JOIN FETCH kb.harcama
        JOIN FETCH kb.yukleyen
        WHERE kb.dosyaHash = :dosyaHash
        """)
    List<KanitBelgesi> findByDosyaHash(
            @Param("dosyaHash") String dosyaHash
    );

    // 3. Harcamaya ait belgeleri getir
    @Query("""
        SELECT kb FROM KanitBelgesi kb
        JOIN FETCH kb.harcama
        JOIN FETCH kb.yukleyen
        WHERE kb.harcama.id = :harcamaId
        """)
    List<KanitBelgesi> findByHarcama_Id(
            @Param("harcamaId") Long harcamaId
    );

    // 4. Yükleyen kullanıcıya göre sayfalı listele
    @Query(
            value = """
            SELECT kb FROM KanitBelgesi kb
            JOIN FETCH kb.harcama
            JOIN FETCH kb.yukleyen
            WHERE kb.yukleyen.id = :kullaniciId
            """,
            countQuery = """
            SELECT COUNT(kb.id) FROM KanitBelgesi kb
            WHERE kb.yukleyen.id = :kullaniciId
            """
    )
    Page<KanitBelgesi> findByYukleyen_Id(
            @Param("kullaniciId") Long kullaniciId,
            Pageable pageable
    );

    // 5. Belge türüne göre sayfalı listele
    @Query(
            value = """
            SELECT kb FROM KanitBelgesi kb
            JOIN FETCH kb.harcama
            JOIN FETCH kb.yukleyen
            WHERE kb.belgeTuru = :belgeTuru
            """,
            countQuery = """
            SELECT COUNT(kb.id) FROM KanitBelgesi kb
            WHERE kb.belgeTuru = :belgeTuru
            """
    )
    Page<KanitBelgesi> findByBelgeTuru(
            @Param("belgeTuru") BelgeTuru belgeTuru,
            Pageable pageable
    );

    // 6. Harcama ve belge türüne göre listele
    @Query("""
        SELECT kb FROM KanitBelgesi kb
        JOIN FETCH kb.harcama
        JOIN FETCH kb.yukleyen
        WHERE kb.harcama.id = :harcamaId
        AND kb.belgeTuru = :belgeTuru
        """)
    List<KanitBelgesi> findByHarcama_IdAndBelgeTuru(
            @Param("harcamaId") Long harcamaId,
            @Param("belgeTuru") BelgeTuru belgeTuru
    );

    // 7. Yüklenme tarihi aralığına göre sayfalı listele
    @Query(
            value = """
            SELECT kb FROM KanitBelgesi kb
            JOIN FETCH kb.harcama
            JOIN FETCH kb.yukleyen
            WHERE kb.yuklenmeTarihi BETWEEN :baslangic AND :bitis
            """,
            countQuery = """
            SELECT COUNT(kb.id) FROM KanitBelgesi kb
            WHERE kb.yuklenmeTarihi BETWEEN :baslangic AND :bitis
            """
    )
    Page<KanitBelgesi> findByYuklenmeTarihiBetween(
            @Param("baslangic") LocalDateTime baslangic,
            @Param("bitis") LocalDateTime bitis,
            Pageable pageable
    );

    // 8. Harcamanın kanıt belgesi var mı?
    boolean existsByHarcama_Id(Long harcamaId);

    Optional<KanitBelgesi> findFirstByHarcama_IdOrderByIdAsc(Long harcamaId);

    // 9. Belge detayını harcama ve yükleyen bilgileriyle getir
    @Query("""
        SELECT kb FROM KanitBelgesi kb
        JOIN FETCH kb.harcama
        JOIN FETCH kb.yukleyen
        WHERE kb.id = :belgeId
        """)
    Optional<KanitBelgesi> belgeDetayiniGetir(
            @Param("belgeId") Long belgeId
    );

    // 10. Kullanıcı belirli harcamaya belge yüklemiş mi?
    boolean existsByHarcama_IdAndYukleyen_Id(
            Long harcamaId,
            Long kullaniciId
    );

    // 11. Harcamaya yüklenen belge sayısı
    long countByHarcama_Id(Long harcamaId);
}
