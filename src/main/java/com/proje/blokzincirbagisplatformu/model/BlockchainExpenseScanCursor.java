package com.proje.blokzincirbagisplatformu.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "blockchain_expense_scan_cursor")
@Getter
@Setter
@NoArgsConstructor
public class BlockchainExpenseScanCursor {

    @Id
    @Column(name = "chain_id")
    private Long chainId;

    @Column(name = "last_scanned_block", nullable = false)
    private Long lastScannedBlock;
}
