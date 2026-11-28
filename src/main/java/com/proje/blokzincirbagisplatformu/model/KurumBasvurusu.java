package com.proje.blokzincirbagisplatformu.model;

import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "kurum_basvurulari")
@Getter
@Setter
@NoArgsConstructor
public class KurumBasvurusu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String kurumAdi;

    @Column(nullable = false, length = 20)
    private String vergiNumarasi;

    @Column(length = 500)
    private String adres;

    @Column(length = 20)
    private String telefon;

    @Column(length = 100)
    private String email;

    @Column(length = 500)
    private String aciklama;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "basvuran_id", nullable = false)
    private Kullanici basvuran;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private KurumBasvuruDurumu durum = KurumBasvuruDurumu.BEKLEMEDE;

    @Column(length = 1000)
    private String kararAciklamasi;

    @Column(nullable = false, updatable = false)
    private LocalDateTime basvuruTarihi;

    private LocalDateTime kararTarihi;

    @PrePersist
    protected void onCreate() {
        basvuruTarihi = LocalDateTime.now();
    }
}
