package com.proje.blokzincirbagisplatformu.model;

import com.proje.blokzincirbagisplatformu.model.enums.TeslimDurumu;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "teslim_kayitlari")
@Getter
@Setter
@NoArgsConstructor
public class TeslimKaydi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kampanya_id", nullable = false)
    private Kampanya kampanya;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "olusturan_id", nullable = false)
    private Kullanici olusturan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TeslimDurumu durum;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String aciklama;

    @Column(name = "teslim_tarihi")
    private LocalDateTime teslimTarihi;

    @Column(name = "kanit_dosya_adi", length = 255)
    private String kanitDosyaAdi;

    @Column(name = "kanit_hash", length = 64)
    private String kanitHash;

    @Column(name = "transaction_hash", length = 66)
    private String transactionHash;

    @Column(name = "olusturma_tarihi", nullable = false, updatable = false)
    private LocalDateTime olusturmaTarihi;

    @PrePersist
    protected void onCreate() {
        if (olusturmaTarihi == null) {
            olusturmaTarihi = LocalDateTime.now();
        }
    }
}
