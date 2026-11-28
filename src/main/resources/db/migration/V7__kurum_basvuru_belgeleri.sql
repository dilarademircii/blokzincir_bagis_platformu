CREATE TABLE kurum_basvuru_belgeleri (
    id BIGSERIAL PRIMARY KEY,
    dosya_adi VARCHAR(255) NOT NULL,
    dosya_yolu VARCHAR(500) NOT NULL,
    dosya_hash VARCHAR(64) NOT NULL,
    basvuru_id BIGINT NOT NULL,
    yukleyen_id BIGINT NOT NULL,
    yuklenme_tarihi TIMESTAMP NOT NULL,
    CONSTRAINT fk_basvuru_belge_basvuru
        FOREIGN KEY (basvuru_id) REFERENCES kurum_basvurulari(id),
    CONSTRAINT fk_basvuru_belge_yukleyen
        FOREIGN KEY (yukleyen_id) REFERENCES kullanicilar(id)
);

CREATE INDEX idx_basvuru_belge_basvuru
    ON kurum_basvuru_belgeleri (basvuru_id);

CREATE UNIQUE INDEX uk_basvuru_belge_hash
    ON kurum_basvuru_belgeleri (dosya_hash);
