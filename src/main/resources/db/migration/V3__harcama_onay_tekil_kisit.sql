ALTER TABLE harcama_onaylari
    ADD CONSTRAINT uk_harcama_onay_harcama
        UNIQUE (harcama_id);