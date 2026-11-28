ALTER TABLE denetim_kayitlari
    ADD COLUMN olay_anahtari VARCHAR(200);

CREATE UNIQUE INDEX uk_denetim_olay_anahtari
    ON denetim_kayitlari (olay_anahtari)
    WHERE olay_anahtari IS NOT NULL;
