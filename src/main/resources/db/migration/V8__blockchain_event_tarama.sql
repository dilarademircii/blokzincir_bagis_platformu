ALTER TABLE blockchain_eventleri
    ADD COLUMN block_hash VARCHAR(66),
    ADD COLUMN contract_address VARCHAR(42),
    ADD COLUMN canonical BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE blockchain_event_tarama_durumu (
    chain_id BIGINT PRIMARY KEY,
    son_taranan_blok BIGINT NOT NULL
);
