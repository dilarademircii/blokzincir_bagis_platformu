ALTER TABLE bildirimler
    ADD COLUMN olay_anahtari VARCHAR(200);

CREATE UNIQUE INDEX uk_bildirim_olay_anahtari
    ON bildirimler (olay_anahtari)
    WHERE olay_anahtari IS NOT NULL;
