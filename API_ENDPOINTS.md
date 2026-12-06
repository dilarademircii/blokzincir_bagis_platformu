# API endpoint contract

Base URL: `http://localhost:8081`. All endpoints use JSON unless marked as
multipart or PDF. All `/api/**` requests require `Authorization: Bearer <JWT>`
except `POST /api/auth/wallet/nonce`, `POST /api/auth/wallet/verify`,
`POST /api/kullanicilar/kayit`, `GET /api/kampanyalar`, and
`GET /api/kampanyalar/{id}`. The legacy `/api/cuzdanlar/nonce` and
`/api/cuzdanlar/imza-dogrula` routes are still protected by JWT. JWT subject is
the verified wallet address; roles are loaded from the current database
account, not trusted from a client or stale JWT claim. Roles: `BAGISCI`,
`KURUM_YONETICISI`, `SISTEM_YONETICISI`, `DENETCI`.

Typical errors: `400` invalid input/domain rule, `401` missing/invalid/expired
JWT or wallet signature, `403` role/ownership denied, `404` missing resource,
`409` duplicate/conflicting state, `500` unexpected server error. Security and
application errors use JSON shaped as
`{ "durum": 403, "kod": "YETKISIZ_ERISIM", "mesaj": "...", "alanHatalari": null }`;
validation errors may populate `alanHatalari`. A controller may return an empty
404 body when the resource is missing or deliberately concealed, so clients
should rely on the status code rather than assume every 404 has a JSON body.
Create operations generally
return `201`, reads/updates `200`, and deletes `204`. DTO field definitions are
the Java request/response records referenced below and the OpenAPI schemas at
`/v3/api-docs`.
The wallet nonce/verification controller's explicit failure responses use
`{ "error": "..." }`; request validation failures use the standard error shape.

The JWT lifetime is 86,400,000 ms (24 hours). On expiry, the frontend should
discard the token and repeat wallet sign-in. Missing or invalid authentication
returns 401; an authenticated user without the required role or ownership
returns 403. The OpenAPI document declares HTTP Bearer/JWT and includes
`x-required-authorization` for controller `@PreAuthorize` policies.

Paginated routes that accept Spring `Pageable` use `page` (zero-based), `size`,
and `sort=property,asc|desc`; routes with explicit `page`/`size` or
`sayfa`/`boyut` parameters use the names and defaults shown in their row.
Where a controller/service omits a special sort rule, use the DTO's documented
default from the route implementation. Uploads use `multipart/form-data`;
download/PDF responses are binary and include a content type.

## 1. Authentication and registration

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/auth/wallet/nonce` | `{ "walletAddress": "0x..." }` → `{ "message": "..." }` | Anonymous; 200/400 |
| POST | `/api/auth/wallet/verify` | `{ "walletAddress": "0x...", "signature": "0x...", "message": "..." }` → `{ "token": "...", "walletAddress": "...", "message": "..." }` | Anonymous; 200/401/403 |
| POST | `/api/kullanicilar/kayit` | `KullaniciKayitRequest` → `KullaniciResponse` | Anonymous; defaults to BAGISCI; 201 |
| POST | `/api/cuzdanlar/nonce` | `{ "cuzdanAdresi": "0x..." }` → `{ "nonce": "..." }` | JWT; legacy wallet operation |
| POST | `/api/cuzdanlar/imza-dogrula` | `{ "cuzdanAdresi": "...", "imzalananMesaj": "...", "imza": "..." }` → `{ "token": "..." }` | JWT; legacy wallet operation |

Wallet sign-in is a two-step challenge: request a nonce, sign the exact returned
message with the wallet, then submit that message and signature. Never accept a
client-supplied role as authorization.
For a first-time user, create the account first (the wallet is initially
unverified), then request `/api/auth/wallet/nonce`, sign the returned `message`,
and call `/api/auth/wallet/verify`. The verification operation marks the
registered wallet verified and returns the JWT. Rejected/expired signatures
must not be treated as a successful login.

For MetaMask `personal_sign`, encode the exact challenge as UTF-8 bytes and pass
those bytes as a `0x`-prefixed hex string. Submit the original plain-text
challenge (not its hex form) to `/verify`; the backend hashes its UTF-8 bytes
with the Ethereum Signed Message prefix.

```javascript
const messageHex = `0x${Array.from(
  new TextEncoder().encode(message),
  byte => byte.toString(16).padStart(2, "0")
).join("")}`;

const signature = await window.ethereum.request({
  method: "personal_sign",
  params: [messageHex, walletAddress]
});
```

## 2. User and profile

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/kullanicilar/profil` | → `KullaniciResponse` | Own profile; JWT |
| GET | `/api/kullanicilar` | → `KullaniciResponse[]` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/{id}` | → `KullaniciResponse` | Self or SISTEM_YONETICISI |
| GET | `/api/kullanicilar/email?email=...` | → `KullaniciResponse` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/email-kontrol?email=...` | → boolean | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/hesap-durumu?hesapDurumu=...` | → `Page<KullaniciResponse>` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/rol?rol=...` | → `Page<KullaniciResponse>` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/kurum/{kurumId}` | → `Page<KullaniciResponse>` | Own KURUM_YONETICISI institution or SISTEM_YONETICISI |
| GET | `/api/kullanicilar/kurum/{kurumId}/hesap-durumu?hesapDurumu=...` | → `Page<KullaniciResponse>` | Own KURUM_YONETICISI institution or SISTEM_YONETICISI |
| GET | `/api/kullanicilar/ara?arama=...` | → `Page<KullaniciResponse>` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/tarih-araligi?baslangic=...&bitis=...` | → `KullaniciResponse[]` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/kurumsuz` | → `Page<KullaniciResponse>` | SISTEM_YONETICISI |
| GET | `/api/kullanicilar/kurum/{kurumId}/rol-sayisi?rol=...` | → number | Own KURUM_YONETICISI institution or SISTEM_YONETICISI |
| GET | `/api/kullanicilar/kurum/{kurumId}/hesap-sayisi?hesapDurumu=...` | → number | Own KURUM_YONETICISI institution or SISTEM_YONETICISI |
| PATCH | `/api/kullanicilar/{id}/hesap-durumu?yeniDurum=...` | → `KullaniciResponse` | SISTEM_YONETICISI |
| DELETE | `/api/kullanicilar/{id}` | No body | SISTEM_YONETICISI; 204 |

Paginated user routes accept Spring `Pageable` parameters (`page`, `size`,
`sort`).

## 3. Wallets

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/cuzdanlar/kullanici/{kullaniciId}` | `CuzdanEkleRequest` → `CuzdanResponse` | Own account; manager/admin rules enforced in service; 201 |
| GET | `/api/cuzdanlar` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/{id}` | → `CuzdanResponse` | JWT |
| GET | `/api/cuzdanlar/adres-kontrol?cuzdanAdresi=...` | → boolean | JWT |
| GET | `/api/cuzdanlar/adrese-gore?cuzdanAdresi=...` | → `CuzdanResponse` | JWT |
| GET | `/api/cuzdanlar/kullanici/{kullaniciId}` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/kullanici/{kullaniciId}/durum?durum=...` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/durum?durum=...` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/ag?agAdi=...` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/kullanici/{kullaniciId}/var-mi?durum=...` | → boolean | JWT |
| GET | `/api/cuzdanlar/dogrulanmis` | → `CuzdanResponse[]` | JWT |
| GET | `/api/cuzdanlar/kullanici/{kullaniciId}/sayi` | → number | JWT |
| GET | `/api/cuzdanlar/ag/sayi?agAdi=...` | → number | JWT |
| GET | `/api/cuzdanlar/adres-ag?adres=...&agAdi=...` | → `CuzdanResponse` | JWT |
| PATCH | `/api/cuzdanlar/{id}/geri-yukle` | No body → `CuzdanResponse` | SISTEM_YONETICISI |
| DELETE | `/api/cuzdanlar/{id}` | No body | SISTEM_YONETICISI; 204 |

## 4. Institution applications

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/kurumlar/basvurular` | `KurumRequest` → `KurumBasvuruResponse` | BAGISCI; 201 |
| GET | `/api/kurumlar/basvurularim` | `Page<KurumBasvuruResponse>` | Own BAGISCI or KURUM_YONETICISI applicant |
| GET | `/api/kurumlar/basvurular?durum=BEKLEMEDE` | `Page<KurumBasvuruResponse>` | SISTEM_YONETICISI |
| GET | `/api/kurumlar/basvurular/{id}` | → `KurumBasvuruResponse` | Own BAGISCI or KURUM_YONETICISI applicant, or SISTEM_YONETICISI |
| PATCH | `/api/kurumlar/basvurular/{id}/karar` | `KurumBasvuruKararRequest` → `KurumBasvuruResponse` | SISTEM_YONETICISI |
| POST | `/api/kurumlar/basvurular/{id}/belgeler` | Multipart part `dosya` → `KurumBasvuruBelgesiResponse` | BAGISCI applicant; PDF/JPEG/PNG, max 10 MB |
| GET | `/api/kurumlar/basvurular/{id}/belgeler` | → `KurumBasvuruBelgesiResponse[]` | Own BAGISCI or KURUM_YONETICISI applicant, or SISTEM_YONETICISI |
| GET | `/api/kurumlar/basvuru-belgeleri/{belgeId}/indir` | → file bytes | Own BAGISCI or KURUM_YONETICISI applicant, or SISTEM_YONETICISI |

Decision request example:
`{ "karar": "REDDEDILDI", "redAciklamasi": "Eksik belge" }`.

## 5. Institution management

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/kurumlar` | `KurumRequest` → `KurumResponse` | SISTEM_YONETICISI |
| GET | `/api/kurumlar` | → `KurumResponse[]` | JWT |
| GET | `/api/kurumlar/{id}` | → `KurumResponse` | JWT |
| GET | `/api/kurumlar/vergi-numarasi?vergiNumarasi=...` | → `KurumResponse` | JWT |
| GET | `/api/kurumlar/email?email=...` | → `KurumResponse` | JWT |
| GET | `/api/kurumlar/ara?kurumAdi=...` | → `Page<KurumResponse>` | JWT |
| GET | `/api/kurumlar/aktiflik?aktif=true` | → `Page<KurumResponse>` | JWT |
| PUT | `/api/kurumlar/{id}` | `KurumGuncelleRequest` → `KurumResponse` | Own KURUM_YONETICISI or SISTEM_YONETICISI |
| PATCH | `/api/kurumlar/{id}/aktiflik?aktif=false` | → `KurumResponse` | SISTEM_YONETICISI |
| GET | `/api/kurumlar/{id}/kampanya-sayisi` | → number | JWT |
| GET | `/api/kurumlar/{id}/kullanici-sayisi` | → number | JWT |
| DELETE | `/api/kurumlar/{id}` | No body | SISTEM_YONETICISI; 204 |

## 6. Campaigns

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/kampanyalar` | `KampanyaRequest` → `KampanyaResponse` | Own KURUM_YONETICISI or SISTEM_YONETICISI; 201 |
| POST | `/api/kampanyalar/{id}/onaya-gonder` | No body → `KampanyaResponse` | Owning KURUM_YONETICISI |
| PUT | `/api/kampanyalar/{id}` | `KampanyaGuncelleRequest` → `KampanyaResponse` | Owning KURUM_YONETICISI or SISTEM_YONETICISI |
| PATCH | `/api/kampanyalar/{id}/karar` | `KampanyaKararRequest` → `KampanyaResponse` | SISTEM_YONETICISI |
| PATCH | `/api/kampanyalar/{id}/iptal` | No body → `KampanyaResponse` | Owning KURUM_YONETICISI or SISTEM_YONETICISI |
| GET | `/api/kampanyalar` | Pageable → active `KampanyaResponse[]` | Anonymous |
| GET | `/api/kampanyalar/{id}` | → `KampanyaResponse` | Anonymous for active campaigns; visibility checked by service for non-active |

## 7. Donations

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/bagislar` | `BagisRequest` → `BagisResponse` | BAGISCI; 201 |
| GET | `/api/bagislar/{id}` | → `BagisResponse` | Owner, institution scope, or authorized role |
| GET | `/api/bagislar/benim?page=0&boyut=10` | `Page<BagisResponse>` | Own BAGISCI donations |
| GET | `/api/bagislar/kampanya/{kampanyaId}?sayfa=0&boyut=10` | `Page<BagisResponse>` | Authorized campaign scope |
| GET | `/api/bagislar/durum?durum=...&sayfa=0&boyut=10` | `Page<BagisResponse>` | Service-scoped |
| GET | `/api/bagislar/bagisci/toplam-tutar?bagisciId=...&durum=...` | `BigDecimal` | Own donor or authorized management scope |
| GET | `/api/bagislar/kampanya/{kampanyaId}/toplam-tutar?durum=...` | `BigDecimal` | Authorized campaign scope |
| GET | `/api/bagislar/kampanya/{kampanyaId}/sayi` | number | Authorized campaign scope |
| GET | `/api/bagislar/bagisci/{bagisciId}/sayi` | number | Own donor or authorized management scope |
| GET | `/api/bagislar/{id}/blockchain-var-mi` | boolean | Donation access scope |
| POST | `/api/bagislar/{id}/blockchain-dogrula?transactionHash=0x...` | → `BagisResponse` | Donation owner / authorized service rules |

## 8. Blockchain

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/blockchain/kontrol` | → chain and contract status object | JWT |
| GET | `/api/blockchain/harcama-kontrol` | → expense contract Sepolia and deployment status | JWT |
| GET | `/api/blockchain/toplam-bakiye` | → `{ "bakiyeWei": "...", "bakiyeEth": "..." }` | JWT |
| GET | `/api/blockchain/kampanya/{kampanyaId}` | → campaign on-chain totals | JWT |
| GET | `/api/blockchain/islemler/ag/{chainId}?sayfa=0&boyut=10` | `Page<BlockchainIslemResponse>` | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/durum?durum=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/tur?islemTuru=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islem/hash/{transactionHash}` | `BlockchainIslemResponse` | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islem/{islemId}` | `BlockchainIslemResponse` | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/bagis/{bagisId}` | `BlockchainIslemResponse[]` | Own BAGISCI donation; KURUM_YONETICISI within own institution; SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/harcama/{harcamaId}` | `BlockchainIslemResponse[]` | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/onaylanmis?sayfa=0&boyut=10` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/onaylanmamis?sayfa=0&boyut=10` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/tarih?baslangic=...&bitis=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/bekleyen?chainId=...` | `BlockchainIslemResponse[]` | SISTEM_YONETICISI or DENETCI |
| GET | `/api/blockchain/islemler/sayi?chainId=...&durum=...` | number | SISTEM_YONETICISI or DENETCI |

Transaction records are readable only by an active, verified administrator or
auditor, at both controller and service layers. Public-to-authenticated chain
status and campaign totals do not expose stored transaction records. Donation
verification and 12-confirmation finality use `/api/bagislar` and the existing
finality service.

## 9. Expenses

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/harcamalar` | `HarcamaRequest` → `HarcamaResponse` | Own KURUM_YONETICISI or SISTEM_YONETICISI; 201 |
| PATCH | `/api/harcamalar/{id}/gerceklesti` | No body → `HarcamaResponse` | Own KURUM_YONETICISI or SISTEM_YONETICISI; confirmed ExpenseRecorded event and evidence required |
| GET | `/api/harcamalar/{id}/blockchain/proposal` | `HarcamaBlockchainCallResponse` | Own KURUM_YONETICISI; approved ETH expense |
| GET | `/api/harcamalar/{id}/blockchain/approval` | `HarcamaBlockchainCallResponse` | SISTEM_YONETICISI; approved ETH expense |
| POST | `/api/harcamalar/{id}/blockchain/confirm` | `{ "transactionHash": "0x..." }` → `HarcamaBlockchainResponse` | SISTEM_YONETICISI; verifies the mined Sepolia approval receipt |
| GET | `/api/harcamalar/{id}` | → `HarcamaResponse` | Service-scoped |
| GET | `/api/harcamalar/kampanya/{kampanyaId}` | Page; `page`, `size` | Authorized campaign scope |
| GET | `/api/harcamalar/kullanici/{kullaniciId}` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/tedarikci/{tedarikciId}` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/durum/{durum}` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/kampanya/{kampanyaId}/durum/{durum}` | Page | Authorized campaign scope |
| GET | `/api/harcamalar/tutar?tutar=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/tarih-araligi?baslangic=...&bitis=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/gerceklesmis` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/gerceklesmemis` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/kampanya/{kampanyaId}/toplam?durum=...&paraBirimi=...` | `BigDecimal` | Authorized campaign scope |
| GET | `/api/harcamalar/kampanya/{kampanyaId}/sayi?durum=...` | number | Authorized campaign scope |
| GET | `/api/harcamalar/arama?arama=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/kanit-belgeli` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/harcamalar/kanit-belgesiz` | Page | SISTEM_YONETICISI or DENETCI |

Expense page routes accept `page` (default 0) and `size` (default 10, maximum
100).

The blockchain proposal and approval calls return calldata only; they never
sign or send a transaction. The new expense registry requires its independently
deployed contract address in `BLOCKCHAIN_EXPENSE_CONTRACT_ADDRESS` and its
on-chain manager/approver allowlists to be configured by the contract owner.
Its `ExpenseRecorded` event is an attestation, not a transfer or proof of
payment. The event consumer requires the configured confirmation count and a
canonical block hash before marking the linked blockchain operation confirmed.

## 10. Expense approvals

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/harcama-onaylari/harcama/{harcamaId}` | `HarcamaOnayResponse[]` | SISTEM_YONETICISI or DENETCI; KURUM_YONETICISI restricted to own institution |
| GET | `/api/harcama-onaylari/kullanici/{kullaniciId}` | Page | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/karar/{karar}` | Page | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/harcama/{harcamaId}/karar/{karar}` | Array | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/kontrol/degerlendirmis-mi?harcamaId=...&kullaniciId=...` | boolean | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/kontrol/karar-var-mi?harcamaId=...&kullaniciId=...&karar=...` | boolean | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/harcama/{harcamaId}/karar-sayisi?karar=...` | number | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/tarih-araligi?baslangic=...&bitis=...` | Page | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/harcama/{harcamaId}/gecmis` | Array | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| GET | `/api/harcama-onaylari/kullanici/{kullaniciId}/gecmis` | Page | SISTEM_YONETICISI, DENETCI, or KURUM_YONETICISI within own institution |
| POST | `/api/harcama-onaylari` | `HarcamaOnayRequest` → `HarcamaOnayResponse` | KURUM_YONETICISI or SISTEM_YONETICISI; 201 |

Paginated approval routes accept `page` and `size` (maximum 100). DENETCI is
read-only and cannot submit decisions.

## 11. Evidence documents

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/kanit-belgeleri` | Multipart `dosya` + JSON part `bilgiler` (`KanitBelgesiRequest`) → `KanitBelgesiResponse` | Owning KURUM_YONETICISI or SISTEM_YONETICISI; 201 |
| GET | `/api/kanit-belgeleri/harcama/{harcamaId}` | Array | Expense scope |
| GET | `/api/kanit-belgeleri/{belgeId}` | Response | Expense scope |
| GET | `/api/kanit-belgeleri/hash/{dosyaHash}` | Array | SISTEM_YONETICISI or DENETCI |
| GET | `/api/kanit-belgeleri/kullanici/{kullaniciId}` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/kanit-belgeleri/tur/{belgeTuru}` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/kanit-belgeleri/harcama/{harcamaId}/tur/{belgeTuru}` | Array | Expense scope |
| GET | `/api/kanit-belgeleri/tarih-araligi?baslangic=...&bitis=...` | Page | SISTEM_YONETICISI or DENETCI |
| GET | `/api/kanit-belgeleri/kontrol/harcama/{harcamaId}` | boolean | Expense scope |
| GET | `/api/kanit-belgeleri/kontrol/kullanici?harcamaId=...&kullaniciId=...` | boolean | SISTEM_YONETICISI or DENETCI |
| GET | `/api/kanit-belgeleri/harcama/{harcamaId}/sayi` | number | Expense scope |
| GET | `/api/kanit-belgeleri/{belgeId}/indir` | File bytes, content type from stored file | Expense scope |

Uploads accept PDF/JPG/JPEG/PNG, maximum 10 MB, and are checked against file
content signatures.

Example:

```http
POST /api/kurumlar/basvurular/18/belgeler
Authorization: Bearer <JWT>
Content-Type: multipart/form-data

dosya=<PDF/JPG/JPEG/PNG file>
```

## 12. Suppliers

| Method | Path | Request / response | Access |
|---|---|---|---|
| POST | `/api/tedarikciler` | `TedarikciRequest` → `TedarikciResponse` | Own KURUM_YONETICISI or SISTEM_YONETICISI; 201 |
| GET | `/api/tedarikciler` | → `TedarikciResponse[]` | SISTEM_YONETICISI or DENETCI across institutions; KURUM_YONETICISI sees own institution and unscoped suppliers |
| GET | `/api/tedarikciler/{id}` | → `TedarikciResponse` | SISTEM_YONETICISI or DENETCI across institutions; KURUM_YONETICISI only own institution or unscoped supplier |
| PUT | `/api/tedarikciler/{id}` | `TedarikciGuncelleRequest` → response | Own KURUM_YONETICISI institution or SISTEM_YONETICISI |
| PATCH | `/api/tedarikciler/{id}/durum?aktif=true` | → response | SISTEM_YONETICISI |

## 13. Notifications

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/bildirimlerim` | Page | Own user |
| GET | `/api/bildirimlerim/durum/{durum}` | Page | Own user |
| GET | `/api/bildirimlerim/tur/{tur}` | Page | Own user |
| GET | `/api/bildirimlerim/tarih-araligi?baslangic=...&bitis=...` | Page | Own user |
| GET | `/api/bildirimlerim/okunmamis-sayisi` | number | Own user |
| GET | `/api/bildirimlerim/en-yeni` | Page | Own user |
| PATCH | `/api/bildirimlerim/{bildirimId}/okundu` | `BildirimResponse` | Own user only |

Paginated notification routes accept `page` and `size` (1–100).

## 14. Audit

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/denetim-kayitlari?baslangic=...&bitis=...&islemTuru=...&kullaniciId=...&varlikTuru=...&varlikId=...` | `Page<DenetimKaydiResponse>` | DENETCI or SISTEM_YONETICISI, read-only |
| GET | `/api/denetim-kayitlari/{id}` | `DenetimKaydiResponse` | DENETCI or SISTEM_YONETICISI, read-only |

Both routes accept Spring `Pageable` parameters (`page`, `size`, `sort`).
Response intentionally excludes IP addresses and raw before/after personal data.

## 15. Reporting

| Method | Path | Request / response | Access |
|---|---|---|---|
| GET | `/api/raporlar/ozet?kampanyaId=...&baslangic=...&bitis=...` | `RaporOzetResponse` (BigDecimal totals and detail rows) | BAGISCI (own), KURUM_YONETICISI (own institution), SISTEM_YONETICISI |
| GET | `/api/raporlar/ozet.pdf?kampanyaId=...&baslangic=...&bitis=...` | `application/pdf` | BAGISCI own data, KURUM_YONETICISI own institution, or SISTEM_YONETICISI |
| GET | `/api/raporlar/denetim.pdf?baslangic=...&bitis=...` | `application/pdf` | DENETCI or SISTEM_YONETICISI |

All date-time filters use ISO-8601, e.g. `2025-01-01T00:00:00`.

## 16. Dashboard and statistics

There is no separate dashboard controller. Use the scoped aggregate routes:
donation totals/counts (`/api/bagislar/**`), campaign counts
(`/api/kurumlar/{id}/kampanya-sayisi`), expense totals/counts
(`/api/harcamalar/kampanya/{kampanyaId}/...`), unread notification count, and
the role-scoped report summary. These routes validate entity ownership or
institution scope in their service layer.

## Request examples

Wallet signup:

```http
POST /api/kullanicilar/kayit
Content-Type: application/json

{
  "ad": "Ada",
  "soyad": "Yilmaz",
  "email": "ada@example.org",
  "telefon": "+905551112233",
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "agAdi": "sepolia"
}
```

Authenticated request:

```http
GET /api/bagislar/benim?page=0&boyut=10
Authorization: Bearer <JWT>
```

Create a donation:

```http
POST /api/bagislar
Authorization: Bearer <JWT>
Content-Type: application/json

{ "kampanyaId": 12, "cuzdanId": 7, "tutar": 0.05, "paraBirimi": "ETH" }
```

The exact validated DTO fields and generated response schemas are published by
Swagger UI at `/swagger-ui/index.html` and `/v3/api-docs`; service-level
ownership checks can further narrow access beyond the role listed above.

## Frontend call sequences

1. **Register and sign in:** `POST /api/kullanicilar/kayit`, then
   `/api/auth/wallet/nonce`, sign the returned message in the wallet, then
   `/api/auth/wallet/verify`. Attach the resulting JWT as a Bearer token.
2. **Apply as an institution:** submit `/api/kurumlar/basvurular`, upload each
   required document to `/api/kurumlar/basvurular/{id}/belgeler`, and poll
   `/api/kurumlar/basvurularim` for the decision.
3. **Run a campaign:** an approved institution manager creates
   `/api/kampanyalar`, sends it for review, then reads the decision using
   `/api/kampanyalar/{id}`.
4. **Donate:** browse `/api/kampanyalar`, create the donation through
   `/api/bagislar`, submit the wallet transaction hash to
   `/api/bagislar/{id}/blockchain-dogrula`, and poll the donation status until
   the existing 12-confirmation finality checker resolves it. Do not mark the
   donation successful based solely on a client receipt or an ingested event.
5. **Review and report:** use role-scoped expense/approval APIs, upload evidence
   before marking an expense realized, and fetch JSON/PDF reports from
   `/api/raporlar`. Auditors have read-only APIs.

## DTO examples used by the endpoint rows

The endpoint tables name the exact request and response DTO for each operation.
Use these reusable JSON examples for rows that reference the same DTO. A route
with no request DTO has no JSON body; query and path parameters remain part of
the URL shown in its row. Standard JSON errors are `400 GECERSIZ_ARGUMAN`,
`401 KIMLIK_DOGRULANMADI`, `403 YETKISIZ_ERISIM`, `404` for a missing resource,
and `409` for duplicate/conflicting data. Error objects are
`{ "durum": 403, "kod": "YETKISIZ_ERISIM", "mesaj": "...", "alanHatalari": null }`.
PDF and file-download routes return bytes rather than JSON.

### Request bodies

`WalletNonceRequest`:

```json
{ "walletAddress": "0x1111111111111111111111111111111111111111" }
```

`WalletVerifyRequest` (sign the exact `message` returned by the nonce route):

```json
{
  "walletAddress": "0x1111111111111111111111111111111111111111",
  "signature": "0x<wallet-signature>",
  "message": "<exact-issued-message>"
}
```

`KullaniciKayitRequest`:

```json
{
  "ad": "Ada",
  "soyad": "Yilmaz",
  "email": "ada@example.org",
  "telefon": "+905551112233",
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "agAdi": "sepolia"
}
```

`CuzdanEkleRequest`:

```json
{
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "agAdi": "sepolia"
}
```

`KurumRequest`:

```json
{
  "kurumAdi": "Umut Vakfi",
  "vergiNumarasi": "1234567890",
  "adres": "Ankara",
  "telefon": "+903121112233",
  "email": "iletisim@example.org",
  "aciklama": "Kurum tanimi"
}
```

`KurumGuncelleRequest` (all fields are optional; `aktif` is intentionally
ignored by this PUT operation and can only be changed through the administrator
PATCH route):

```json
{
  "kurumAdi": "Umut Vakfi",
  "vergiNumarasi": "1234567890",
  "adres": "Ankara",
  "telefon": "+903121112233",
  "email": "iletisim@example.org",
  "aciklama": "Guncel kurum tanimi"
}
```

`KurumBasvuruKararRequest`:

```json
{ "karar": "REDDEDILDI", "aciklama": "Eksik belge" }
```

`KampanyaRequest`:

```json
{
  "baslik": "Egitim destegi",
  "aciklama": "Ogrencilere destek",
  "hedefTutar": 10.00,
  "paraBirimi": "ETH",
  "kurumId": 4,
  "baslangicTarihi": "2026-01-01T00:00:00",
  "bitisTarihi": "2026-12-31T23:59:59"
}
```

`KampanyaGuncelleRequest`:

```json
{
  "baslik": "Guncel baslik",
  "aciklama": "Guncel aciklama",
  "hedefTutar": 12.50,
  "paraBirimi": "ETH",
  "baslangicTarihi": "2026-01-01T00:00:00",
  "bitisTarihi": "2026-12-31T23:59:59"
}
```

`KampanyaKararRequest`:

```json
{ "karar": "AKTIF", "aciklama": "Onaylandi" }
```

`BagisRequest`:

```json
{
  "tutar": 0.05,
  "kampanyaId": 12,
  "cuzdanId": 7,
  "paraBirimi": "ETH"
}
```

`HarcamaRequest`:

```json
{
  "baslik": "Egitim malzemesi",
  "aciklama": "Fatura edilen malzeme",
  "tutar": 2.50,
  "paraBirimi": "ETH",
  "kampanyaId": 12,
  "tedarikciId": 9
}
```

`HarcamaOnayRequest`:

```json
{ "harcamaId": 15, "karar": "ONAYLANDI", "aciklama": "Belgeler uygun" }
```

`KanitBelgesiRequest` is the JSON `bilgiler` multipart part; include the file in
the `dosya` part:

```json
{ "harcamaId": 15, "belgeTuru": "FATURA" }
```

`TedarikciRequest`:

```json
{
  "firmaAdi": "Ornek Tedarik",
  "vergiNumarasi": "1234567890",
  "email": "tedarik@example.org",
  "telefon": "+905551112233",
  "adres": "Ankara",
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111"
}
```

`TedarikciGuncelleRequest` (the `aktif` field is ignored here; use the
administrator-only `/api/tedarikciler/{id}/durum` route to change status):

```json
{
  "firmaAdi": "Guncel Tedarik",
  "vergiNumarasi": "1234567890",
  "email": "tedarik@example.org",
  "telefon": "+905551112233",
  "adres": "Ankara",
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111"
}
```

### Success response examples

The following DTO examples define the JSON property names and representative
types used by the endpoint rows. IDs, addresses, amounts, and timestamps are
illustrative.

`KullaniciResponse`:

```json
{
  "id": 7, "ad": "Ada", "soyad": "Yilmaz", "email": "ada@example.org",
  "telefon": "+905551112233", "rol": "BAGISCI", "hesapDurumu": "AKTIF",
  "kurumId": null, "kurumAdi": null,
  "olusturmaTarihi": "2026-11-28T10:00:00",
  "guncellemeTarihi": "2026-11-28T10:00:00"
}
```

`CuzdanResponse`:

```json
{
  "id": 7, "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "durum": "DOGRULANDI", "kullaniciId": 7, "agAdi": "sepolia",
  "olusturmaTarihi": "2026-11-28T10:00:00",
  "dogrulamaTarihi": "2026-11-28T10:01:00"
}
```

`KurumBasvuruResponse`:

```json
{
  "id": 3, "kurumAdi": "Umut Vakfi", "vergiNumarasi": "1234567890",
  "adres": "Ankara", "telefon": "+903121112233",
  "email": "iletisim@example.org", "aciklama": "Kurum tanimi",
  "basvuranId": 7, "basvuranAdSoyad": "Ada Yilmaz",
  "durum": "BEKLEMEDE", "kararAciklamasi": null,
  "basvuruTarihi": "2026-11-28T10:00:00", "kararTarihi": null
}
```

`KurumBasvuruBelgesiResponse`:

```json
{
  "id": 8, "basvuruId": 3, "dosyaAdi": "belge.pdf",
  "dosyaHash": "<sha256>", "yukleyenId": 7,
  "yuklenmeTarihi": "2026-11-28T10:05:00"
}
```

`KurumResponse`:

```json
{
  "id": 4, "kurumAdi": "Umut Vakfi", "vergiNumarasi": "1234567890",
  "adres": "Ankara", "telefon": "+903121112233",
  "email": "iletisim@example.org", "aciklama": "Kurum tanimi",
  "aktif": true, "kullaniciSayisi": 1, "kampanyaSayisi": 0,
  "olusturmaTarihi": "2026-11-28T10:00:00"
}
```

`KampanyaResponse`:

```json
{
  "id": 12, "baslik": "Egitim destegi", "aciklama": "Ogrencilere destek",
  "hedefTutar": 10.00, "paraBirimi": "ETH", "durum": "AKTIF",
  "kurumId": 4, "kurumAdi": "Umut Vakfi", "toplamBagisTutari": 1.25,
  "baslangicTarihi": "2026-01-01T00:00:00",
  "bitisTarihi": "2026-12-31T23:59:59",
  "olusturmaTarihi": "2026-11-28T10:00:00"
}
```

`BagisResponse`:

```json
{
  "id": 21, "tutar": 0.05, "paraBirimi": "ETH", "durum": "BEKLEMEDE",
  "kampanyaId": 12, "kampanyaBasligi": "Egitim destegi",
  "bagisciId": 7, "bagisciAdSoyad": "Ada Yilmaz", "cuzdanId": 7,
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "transactionHash": null, "olusturmaTarihi": "2026-11-28T10:10:00"
}
```

`HarcamaResponse`:

```json
{
  "id": 15, "baslik": "Egitim malzemesi", "aciklama": "Fatura edilen malzeme",
  "tutar": 2.50, "paraBirimi": "ETH", "durum": "ONAYLANDI",
  "kampanyaId": 12, "kampanyaBasligi": "Egitim destegi",
  "tedarikciId": 9, "tedarikciAdi": "Ornek Tedarik",
  "olusturanId": 8, "olusturanAdSoyad": "Yonetici Ornek",
  "olusturmaTarihi": "2026-11-28T11:00:00",
  "gerceklesmeTarihi": null
}
```

`HarcamaOnayResponse`:

```json
{
  "id": 17, "harcamaId": 15, "harcamaBasligi": "Egitim malzemesi",
  "onaylayanId": 1, "onaylayanAdSoyad": "Admin Ornek",
  "karar": "ONAYLANDI", "aciklama": "Belgeler uygun",
  "onayTarihi": "2026-11-28T11:10:00"
}
```

`KanitBelgesiResponse`:

```json
{
  "id": 19, "dosyaAdi": "fatura.pdf", "dosyaHash": "<sha256>",
  "belgeTuru": "FATURA", "harcamaId": 15,
  "harcamaBasligi": "Egitim malzemesi",
  "yukleyenId": 8, "yukleyenAdSoyad": "Yonetici Ornek",
  "yuklenmeTarihi": "2026-11-28T11:05:00"
}
```

`TedarikciResponse`:

```json
{
  "id": 9, "firmaAdi": "Ornek Tedarik", "vergiNumarasi": "1234567890",
  "email": "tedarik@example.org", "telefon": "+905551112233",
  "adres": "Ankara",
  "cuzdanAdresi": "0x1111111111111111111111111111111111111111",
  "kurumId": 4, "aktif": true,
  "olusturmaTarihi": "2026-11-28T10:00:00"
}
```

`BildirimResponse`:

```json
{
  "id": 31, "baslik": "Basvuru alindi", "mesaj": "Basvurunuz kaydedildi.",
  "bildirimTuru": "SISTEM", "durum": "OKUNMADI", "kullaniciId": 7,
  "olusturmaTarihi": "2026-11-28T10:00:00", "okunmaTarihi": null
}
```

`BlockchainIslemResponse`:

```json
{
  "id": 41, "islemTuru": "BAGIS", "durum": "ONAYLANDI",
  "transactionHash": "0x<64-hex-characters>", "chainId": 11155111,
  "tutar": 0.05,
  "gonderenAdres": "0x1111111111111111111111111111111111111111",
  "aliciAdres": "0x2222222222222222222222222222222222222222",
  "bagisId": 21, "harcamaId": null, "blokNumarasi": 12345678,
  "olusturmaTarihi": "2026-11-28T10:15:00",
  "onaylanmaTarihi": "2026-11-28T10:16:00"
}
```

`DenetimKaydiResponse`:

```json
{
  "id": 52, "kullaniciId": 7, "islemTuru": "KULLANICI_KAYDI_OLUSTURULDU",
  "varlikTuru": "Kullanici", "varlikId": 7,
  "islemTarihi": "2026-11-28T10:00:00"
}
```

`RaporOzetResponse`:

```json
{
  "baslangic": "2026-01-01T00:00:00",
  "bitis": "2026-12-31T23:59:59",
  "bagislar": [{
    "paraBirimi": "ETH", "basariliToplam": 1.25,
    "basariliSayisi": 4, "basarisizSayisi": 0, "bekleyenSayisi": 1
  }],
  "harcamalar": [{
    "paraBirimi": "ETH", "gerceklesenToplam": 0.50,
    "onaylananToplam": 0.25, "reddedilenToplam": 0.00,
    "gerceklesenSayisi": 1, "onaylananSayisi": 1, "reddedilenSayisi": 0
  }]
}
```

For `BAGISCI`, `harcamalar` is empty to prevent cross-institution expense
aggregates from being exposed; the example above shows the complete shape for
an authorized institution manager or system administrator.

Scalar response bodies are JSON scalars (`true`, `12`, or `10.50`); collection
responses are JSON arrays. Paginated responses use Spring `Page<T>` metadata,
for example:

```json
{
  "content": [],
  "pageable": { "pageNumber": 0, "pageSize": 10 },
  "totalElements": 0,
  "totalPages": 0,
  "size": 10,
  "number": 0,
  "numberOfElements": 0,
  "first": true,
  "last": true,
  "empty": true
}
```

OpenAPI `/v3/api-docs` is the generated schema authority for required fields,
nullability, and enum constraints. The endpoint contract test checks every
documented method/path against the generated OpenAPI operations.

## Deployed Sepolia contract identity

The configured Sepolia address has verified source on
[Sepolia Etherscan](https://sepolia.etherscan.io/address/0x1E857D23Af68ec39a39b3336f071AA5967A6724d#code)
with exact deployed-bytecode match, compiler `0.8.20`, optimization disabled
(200 runs setting), and Shanghai EVM target. Its published ABI includes
`BagisYapildi(uint256,address,uint256,uint256)` with the first two fields
indexed, plus `ParaCekildi`, `paraCek`, `toplamBakiye`, `kampanyaToplamlari`,
`cuzdanBagislari`, and `yonetici`. This matches the first Solidity version
provided in the conversation; the second version does not contain the same
withdrawal event/function and getter interface. This is source/ABI evidence,
not evidence that a live donation transaction was sent by this application.
