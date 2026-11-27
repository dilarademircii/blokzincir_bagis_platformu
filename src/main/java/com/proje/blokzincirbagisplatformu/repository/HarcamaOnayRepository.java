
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

    Page<HarcamaOnay> findByOnaylayan_Id(
            Long kullaniciId, Pageable pageable
    );

    Page<HarcamaOnay> findByKarar(
            OnayKarari karar, Pageable pageable
    );

    List<HarcamaOnay> findByHarcama_IdAndKarar(
            Long harcamaId, OnayKarari karar
    );

    boolean existsByHarcama_IdAndOnaylayan_Id(
            Long harcamaId, Long kullaniciId
    );

    boolean existsByHarcama_IdAndOnaylayan_IdAndKarar(
            Long harcamaId,
            Long kullaniciId,
            OnayKarari karar
    );

    boolean existsByHarcama_Id(Long harcamaId);

    long countByHarcama_IdAndKarar(
            Long harcamaId, OnayKarari karar
    );

    Page<HarcamaOnay> findByOnayTarihiBetween(
            LocalDateTime baslangic,
            LocalDateTime bitis,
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
        JOIN FETCH ho.harcama
        JOIN FETCH ho.onaylayan
        WHERE ho.onaylayan.id = :kullaniciId
        ORDER BY ho.onayTarihi DESC
        """)
    Page<HarcamaOnay> kullaniciOnayGecmisiniGetir(
            @Param("kullaniciId") Long kullaniciId,
            Pageable pageable
    );
}
