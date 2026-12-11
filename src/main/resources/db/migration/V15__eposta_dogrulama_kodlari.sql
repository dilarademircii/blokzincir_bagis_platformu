CREATE TABLE eposta_dogrulama_kodlari (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(100) NOT NULL,
    kod_hash VARCHAR(255) NOT NULL,
    tur VARCHAR(30) NOT NULL,
    ad VARCHAR(50),
    soyad VARCHAR(50),
    sifre_hash VARCHAR(255),
    son_kullanma_tarihi TIMESTAMP NOT NULL,
    kullanildi BOOLEAN NOT NULL DEFAULT FALSE,
    olusturma_tarihi TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_eposta_dogrulama_email_tur
    ON eposta_dogrulama_kodlari (LOWER(email), tur, kullanildi, olusturma_tarihi DESC);
