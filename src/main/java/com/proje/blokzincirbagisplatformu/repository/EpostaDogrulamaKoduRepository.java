package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.EpostaDogrulamaKodu;
import com.proje.blokzincirbagisplatformu.model.enums.DogrulamaTuru;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EpostaDogrulamaKoduRepository extends JpaRepository<EpostaDogrulamaKodu, Long> {

    Optional<EpostaDogrulamaKodu> findTopByEmailIgnoreCaseAndTurAndKullanildiFalseOrderByOlusturmaTarihiDesc(
            String email,
            DogrulamaTuru tur
    );

    Optional<EpostaDogrulamaKodu> findTopByEmailIgnoreCaseAndTurOrderByOlusturmaTarihiDesc(
            String email,
            DogrulamaTuru tur
    );

    @Modifying
    @Query("""
            UPDATE EpostaDogrulamaKodu k
            SET k.kullanildi = true
            WHERE LOWER(k.email) = LOWER(:email)
              AND k.tur = :tur
              AND k.kullanildi = false
            """)
    void aktifKodlariIptalEt(
            @Param("email") String email,
            @Param("tur") DogrulamaTuru tur
    );
}
