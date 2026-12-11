CREATE TABLE teslim_kayitlari (
    id BIGSERIAL PRIMARY KEY,
    kampanya_id BIGINT NOT NULL REFERENCES kampanyalar(id),
    olusturan_id BIGINT NOT NULL REFERENCES kullanicilar(id),
    durum VARCHAR(30) NOT NULL,
    aciklama TEXT NOT NULL,
    teslim_tarihi TIMESTAMP,
    kanit_dosya_adi VARCHAR(255),
    kanit_hash VARCHAR(64),
    transaction_hash VARCHAR(66),
    olusturma_tarihi TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_teslim_kayitlari_kampanya
    ON teslim_kayitlari (kampanya_id, olusturma_tarihi DESC);
