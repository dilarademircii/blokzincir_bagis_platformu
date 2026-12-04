CREATE TABLE admin_bootstrap_state (
    id BIGINT PRIMARY KEY,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    hedef_cuzdan_adresi VARCHAR(42),
    nonce VARCHAR(255),
    challenge_olusturulma_tarihi TIMESTAMP,
    challenge_sona_erme_tarihi TIMESTAMP,
    CONSTRAINT ck_admin_bootstrap_state_singleton CHECK (id = 1)
);

INSERT INTO admin_bootstrap_state (
    id,
    consumed,
    hedef_cuzdan_adresi,
    nonce,
    challenge_olusturulma_tarihi,
    challenge_sona_erme_tarihi
)
SELECT
    1,
    EXISTS (
        SELECT 1
        FROM kullanicilar
        WHERE rol = 'SISTEM_YONETICISI'
    ),
    NULL,
    NULL,
    NULL,
    NULL;
