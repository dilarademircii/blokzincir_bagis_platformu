package com.proje.blokzincirbagisplatformu.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "admin_bootstrap_state")
@Getter
@Setter
@NoArgsConstructor
public class AdminBootstrapState {

    @Id
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "consumed", nullable = false)
    private boolean consumed;

    @Column(name = "hedef_cuzdan_adresi", length = 42)
    private String hedefCuzdanAdresi;

    @Column(length = 255)
    private String nonce;

    @Column(name = "challenge_olusturulma_tarihi")
    private LocalDateTime challengeOlusturulmaTarihi;

    @Column(name = "challenge_sona_erme_tarihi")
    private LocalDateTime challengeSonaErmeTarihi;
}
