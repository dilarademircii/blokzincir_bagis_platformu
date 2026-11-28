ALTER TABLE tedarikciler
    ADD COLUMN kurum_id BIGINT;

ALTER TABLE tedarikciler
    ADD CONSTRAINT fk_tedarikci_kurum
        FOREIGN KEY (kurum_id) REFERENCES kurumlar(id);

CREATE INDEX idx_tedarikci_kurum
    ON tedarikciler (kurum_id);
