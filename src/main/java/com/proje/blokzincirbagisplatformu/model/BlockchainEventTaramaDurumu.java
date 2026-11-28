package com.proje.blokzincirbagisplatformu.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "blockchain_event_tarama_durumu")
@Getter
@Setter
@NoArgsConstructor
public class BlockchainEventTaramaDurumu {

    @Id
    @Column(name = "chain_id")
    private Long chainId;

    @Column(name = "son_taranan_blok", nullable = false)
    private Long sonTarananBlok;
}
