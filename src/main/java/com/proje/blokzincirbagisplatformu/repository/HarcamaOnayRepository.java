
package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.HarcamaOnay;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HarcamaOnayRepository
        extends JpaRepository<HarcamaOnay, Long> {

    List<HarcamaOnay> findByHarcama_Id(Long harcamaId);

    List<HarcamaOnay> findByHarcama_IdAndHarcama_Kampanya_Kurum_Id(
            Long harcamaId, Long kurumId
    );

    Page<HarcamaOnay> findByOnaylayan_Id(
            Long kullaniciId, Pageable pageable
    );

    Page<HarcamaOnay> findByOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
            Long kullaniciId, Long kurumId, Pageable pageable
    );

    Page<HarcamaOnay> findByKarar(
            OnayKarari karar, Pageable pageable
    );

    Page<HarcamaOnay> findByKararAndHarcama_Kampanya_Kurum_Id(
            OnayKarari karar, Long kurumId, Pageable pageable
    );

    List<HarcamaOnay> findByHarcama_IdAndKarar(
            Long harcamaId, OnayKarari karar
    );

    List<HarcamaOnay> findByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
            Long harcamaId, OnayKarari karar, Long kurumId
    );

    boolean existsByHarcama_IdAndOnaylayan_Id(
            Long harcamaId, Long kullaniciId
    );

    boolean existsByHarcama_IdAndOnaylayan_IdAndHarcama_Kampanya_Kurum_Id(
            Long harcamaId, Long kullaniciId, Long kurumId
    );

    boolean existsByHarcama_IdAndOnaylayan_IdAndKarar(
            Long harcamaId,
            Long kullaniciId,
            OnayKarari karar
    );

    boolean existsByHarcama_IdAndOnaylayan_IdAndKararAndHarcama_Kampanya_Kurum_Id(
            Long harcamaId,
            Long kullaniciId,
            OnayKarari karar,
            Long kurumId
    );

    boolean existsByHarcama_Id(Long harcamaId);

    long countByHarcama_IdAndKarar(
            Long harcamaId, OnayKarari karar
    );

    long countByHarcama_IdAndKararAndHarcama_Kampanya_Kurum_Id(
            Long harcamaId, OnayKarari karar, Long kurumId
    );

    Page<HarcamaOnay> findByOnayTarihiBetween(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Pageable pageable
    );

    Page<HarcamaOnay> findByOnayTarihiBetweenAndHarcama_Kampanya_Kurum_Id(
            LocalDateTime baslangic,
            LocalDateTime bitis,
            Long kurumId,
            Pageable pageable
    );

    @Query("""
        SELECT ho FROM HarcamaOnay ho
        JOIN FETCH ho.harcama
        JOIN FETCH ho.onaylayan
        WHERE ho.harcama.id = :harcamaId
        ORDER BY ho.onayTarihi DESC
        """)
    List<HarcamaOnay> harcamaOnayGecmisiniGetir(
            @Param("harcamaId") Long harcamaId
    );

    @Query("""
        SELECT ho FROM HarcamaOnay ho
        JOIN FETCH ho.harcama h
        JOIN FETCH ho.onaylayan
        WHERE h.id = :harcamaId
          AND h.kampanya.kurum.id = :kurumId
        ORDER BY ho.onayTarihi DESC
        """)
    List<HarcamaOnay> harcamaOnayGecmisiniKurumIcinGetir(
            @Param("harcamaId") Long harcamaId,
            @Param("kurumId") Long kurumId
    );

    @Query("""
        SELECT ho FROM HarcamaOnay ho
        JOIN FETCH ho.harcama
        JOIN FETCH ho.onaylayan
        WHERE ho.onaylayan.id = :kullaniciId
        ORDER BY ho.onayTarihi DESC
        """)
    Page<HarcamaOnay> kullaniciOnayGecmisiniGetir(
            @Param("kullaniciId") Long kullaniciId,
            Pageable pageable
    );

    @Query("""
        SELECT ho FROM HarcamaOnay ho
        JOIN FETCH ho.harcama h
        JOIN FETCH ho.onaylayan
        WHERE ho.onaylayan.id = :kullaniciId
          AND h.kampanya.kurum.id = :kurumId
        ORDER BY ho.onayTarihi DESC
        """)
    Page<HarcamaOnay> kullaniciOnayGecmisiniKurumIcinGetir(
            @Param("kullaniciId") Long kullaniciId,
            @Param("kurumId") Long kurumId,
            Pageable pageable
    );
}
