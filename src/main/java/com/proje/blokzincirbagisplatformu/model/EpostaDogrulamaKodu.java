package com.proje.blokzincirbagisplatformu.model;

import com.proje.blokzincirbagisplatformu.model.enums.DogrulamaTuru;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "eposta_dogrulama_kodlari")
@Getter
@Setter
@NoArgsConstructor
public class EpostaDogrulamaKodu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "kod_hash", nullable = false, length = 255)
    private String kodHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DogrulamaTuru tur;

    @Column(length = 50)
    private String ad;

    @Column(length = 50)
    private String soyad;

    @Column(name = "sifre_hash", length = 255)
    private String sifreHash;

    @Column(name = "son_kullanma_tarihi", nullable = false)
    private LocalDateTime sonKullanmaTarihi;

    @Column(nullable = false)
    private boolean kullanildi = false;

    @Column(name = "olusturma_tarihi", nullable = false, updatable = false)
    private LocalDateTime olusturmaTarihi;

    @PrePersist
    protected void onCreate() {
        if (olusturmaTarihi == null) {
            olusturmaTarihi = LocalDateTime.now();
        }
    }
}
