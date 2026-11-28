package com.proje.blokzincirbagisplatformu.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tedarikciler")
@Getter
@Setter
@NoArgsConstructor
public class Tedarikci {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String firmaAdi;

    @Column(length = 20)
    private String vergiNumarasi;

    @Column(length = 100)
    private String email;

    @Column(length = 20)
    private String telefon;

    @Column(length = 500)
    private String adres;
    @Column(name = "cuzdan_adresi", unique = true, length = 42)
    private String cuzdanAdresi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kurum_id")
    private Kurum kurum;

    @Column(nullable = false)
    private Boolean aktif = true;

    @OneToMany(mappedBy = "tedarikci", fetch = FetchType.LAZY)
    private List<Harcama> harcamalar = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private LocalDateTime olusturmaTarihi;

    @PrePersist
    protected void onCreate() {
        olusturmaTarihi = LocalDateTime.now();
    }
}
