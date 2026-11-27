ALTER TABLE tedarikciler
    ADD COLUMN cuzdan_adresi VARCHAR(42);

ALTER TABLE tedarikciler
    ADD CONSTRAINT uk_tedarikci_cuzdan_adresi
        UNIQUE (cuzdan_adresi);