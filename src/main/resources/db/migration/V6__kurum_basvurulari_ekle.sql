CREATE TABLE kurum_basvurulari (
    id BIGSERIAL PRIMARY KEY,
    kurum_adi VARCHAR(150) NOT NULL,
    vergi_numarasi VARCHAR(20) NOT NULL,
    adres VARCHAR(500),
    telefon VARCHAR(20),
    email VARCHAR(100),
    aciklama VARCHAR(500),
    basvuran_id BIGINT NOT NULL,
    durum VARCHAR(30) NOT NULL,
    karar_aciklamasi VARCHAR(1000),
    basvuru_tarihi TIMESTAMP NOT NULL,
    karar_tarihi TIMESTAMP,
    CONSTRAINT fk_kurum_basvurusu_basvuran
        FOREIGN KEY (basvuran_id) REFERENCES kullanicilar(id)
);

CREATE UNIQUE INDEX uk_kurum_basvuru_bekleyen_vergi
    ON kurum_basvurulari (vergi_numarasi)
    WHERE durum = 'BEKLEMEDE';

CREATE UNIQUE INDEX uk_kurum_basvuru_bekleyen_basvuran
    ON kurum_basvurulari (basvuran_id)
    WHERE durum = 'BEKLEMEDE';

CREATE INDEX idx_kurum_basvuru_durum_tarih
    ON kurum_basvurulari (durum, basvuru_tarihi);
