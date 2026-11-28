package com.proje.blokzincirbagisplatformu.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "kurum_basvuru_belgeleri")
@Getter
@Setter
@NoArgsConstructor
public class KurumBasvuruBelgesi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dosya_adi", nullable = false, length = 255)
    private String dosyaAdi;

    @Column(name = "dosya_yolu", nullable = false, length = 500)
    private String dosyaYolu;

    @Column(name = "dosya_hash", nullable = false, length = 64)
    private String dosyaHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "basvuru_id", nullable = false)
    private KurumBasvurusu basvuru;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "yukleyen_id", nullable = false)
    private Kullanici yukleyen;

    @Column(name = "yuklenme_tarihi", nullable = false, updatable = false)
    private LocalDateTime yuklenmeTarihi;

    @PrePersist
    protected void onCreate() {
        yuklenmeTarihi = LocalDateTime.now();
    }
}
