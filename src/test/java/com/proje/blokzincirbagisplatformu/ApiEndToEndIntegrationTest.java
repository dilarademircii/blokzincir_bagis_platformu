package com.proje.blokzincirbagisplatformu;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.support.TestDatabaseProperties;
import io.jsonwebtoken.Jwts;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiEndToEndIntegrationTest {

    @DynamicPropertySource
    static void configureDedicatedTestDatabase(
            DynamicPropertyRegistry registry) {
        TestDatabaseProperties.register(registry);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private CuzdanRepository cuzdanRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @org.springframework.beans.factory.annotation.Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void verifyDedicatedDatabase() {
        TestDatabaseProperties.assertDedicatedDatabase(jdbcTemplate);
    }

    @Test
    @Transactional
    void walletLoginInstitutionCampaignSupplierDonationAndAuditFlow()
            throws Exception {
        Credentials applicantCredentials = testCredentials();
        String applicantEmail = uniqueEmail("applicant");
        registerDonor(applicantCredentials, applicantEmail);

        WalletSession applicant = login(
                applicantCredentials, true, true);
        assertExpiredTokenRejected(applicant.walletAddress());

        Credentials adminCredentials = testCredentials();
        createSystemAdministrator(adminCredentials);
        WalletSession administrator = login(
                adminCredentials, false, false);

        String institutionName = "E2E institution " + UUID.randomUUID();
        String taxNumber = "E2E" + UUID.randomUUID()
                .toString().replace("-", "").substring(0, 16);
        String applicationBody = json(Map.of(
                "kurumAdi", institutionName,
                "vergiNumarasi", taxNumber,
                "adres", "Test address",
                "telefon", "+905551112233",
                "email", "institution@example.test",
                "aciklama", "Automated end-to-end test"));

        JsonNode application = responseJson(mockMvc.perform(post(
                                "/api/kurumlar/basvurular")
                        .header("Authorization", bearer(applicant.token()))
                        .contentType("application/json")
                        .content(applicationBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durum").value("BEKLEMEDE"))
                .andReturn());
        long applicationId = application.path("id").asLong();
        assertTrue(applicationId > 0);

        mockMvc.perform(patch(
                        "/api/kurumlar/basvurular/{id}/karar", applicationId)
                        .header("Authorization",
                                bearer(administrator.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "karar", "ONAYLANDI",
                                "aciklama", "Test application approved"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("ONAYLANDI"));

        Kullanici promotedApplicant = kullaniciRepository
                .findByEmailIgnoreCase(applicantEmail)
                .orElseThrow();
        assertEquals(KullaniciRol.KURUM_YONETICISI,
                promotedApplicant.getRol());
        assertNotNull(promotedApplicant.getKurum());

        mockMvc.perform(get("/api/kullanicilar/profil")
                        .header("Authorization", bearer(applicant.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("KURUM_YONETICISI"));

        long campaignId = createCampaign(applicant, promotedApplicant);
        mockMvc.perform(post(
                        "/api/kampanyalar/{id}/onaya-gonder", campaignId)
                        .header("Authorization",
                                bearer(administrator.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(
                        "/api/kampanyalar/{id}/onaya-gonder", campaignId)
                        .header("Authorization", bearer(applicant.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("ONAY_BEKLIYOR"));

        mockMvc.perform(patch(
                        "/api/kampanyalar/{id}/karar", campaignId)
                        .header("Authorization",
                                bearer(administrator.token()))
                        .contentType("application/json")
                        .content(json(Map.of("karar", "AKTIF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("AKTIF"));

        long rejectedCampaignId = createCampaign(applicant, promotedApplicant);
        mockMvc.perform(post(
                        "/api/kampanyalar/{id}/onaya-gonder",
                        rejectedCampaignId)
                        .header("Authorization", bearer(applicant.token())))
                .andExpect(status().isOk());
        mockMvc.perform(patch(
                        "/api/kampanyalar/{id}/karar",
                        rejectedCampaignId)
                        .header("Authorization",
                                bearer(administrator.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "karar", "REDDEDILDI",
                                "aciklama", "Rejected by test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durum").value("REDDEDILDI"));

        String supplierName = "E2E supplier " + UUID.randomUUID();
        JsonNode supplier = responseJson(mockMvc.perform(post(
                                "/api/tedarikciler")
                        .header("Authorization", bearer(applicant.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "firmaAdi", supplierName,
                                "email", "supplier@example.test",
                                "telefon", "+905551112233",
                                "adres", "Supplier test address"))))
                .andExpect(status().isCreated())
                .andReturn());
        long supplierId = supplier.path("id").asLong();
        assertTrue(supplierId > 0);

        mockMvc.perform(get("/api/tedarikciler/{id}", supplierId)
                        .header("Authorization",
                                bearer(administrator.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firmaAdi").value(supplierName));

        String updatedSupplierName = supplierName + " updated";
        mockMvc.perform(put("/api/tedarikciler/{id}", supplierId)
                        .header("Authorization", bearer(applicant.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "firmaAdi", updatedSupplierName))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firmaAdi")
                        .value(updatedSupplierName));

        mockMvc.perform(patch("/api/tedarikciler/{id}/durum", supplierId)
                        .header("Authorization",
                                bearer(administrator.token()))
                        .queryParam("aktif", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aktif").value(false));

        long listedCampaignId = campaignId;
        JsonNode campaignList = responseJson(mockMvc.perform(get(
                                "/api/kampanyalar")
                        .header("Authorization", bearer(applicant.token()))
                        .queryParam("page", "0")
                        .queryParam("size", "10")
                        .queryParam("sort", "id,desc"))
                .andExpect(status().isOk())
                .andReturn());
        assertTrue(containsId(campaignList, listedCampaignId),
                "Active campaign should be present in the paginated listing.");

        Credentials donorCredentials = testCredentials();
        registerDonor(donorCredentials, uniqueEmail("donor"));
        WalletSession donor = login(donorCredentials, false, true);
        Cuzdan donorWallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(donor.walletAddress())
                .orElseThrow();

        JsonNode donation = responseJson(mockMvc.perform(post("/api/bagislar")
                        .header("Authorization", bearer(donor.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "tutar", 1,
                                "kampanyaId", campaignId,
                                "cuzdanId", donorWallet.getId(),
                                "paraBirimi", "ETH"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durum").value("BEKLEMEDE"))
                .andReturn());
        long donationId = donation.path("id").asLong();
        assertTrue(donationId > 0);

        mockMvc.perform(get(
                        "/api/blockchain/islemler/bagis/{bagisId}", donationId)
                        .header("Authorization", bearer(donor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get(
                        "/api/blockchain/islemler/bagis/{bagisId}", donationId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(
                        "/api/blockchain/islemler/bagis/{bagisId}", donationId)
                        .header("Authorization", bearer(applicant.token())))
                .andExpect(status().isOk());
        mockMvc.perform(get(
                        "/api/blockchain/islemler/bagis/{bagisId}", donationId)
                        .header("Authorization", bearer(administrator.token())))
                .andExpect(status().isOk());

        Credentials otherDonorCredentials = testCredentials();
        registerDonor(otherDonorCredentials, uniqueEmail("other-donor"));
        WalletSession otherDonor = login(
                otherDonorCredentials, false, false);
        Cuzdan otherDonorWallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(otherDonor.walletAddress())
                .orElseThrow();
        JsonNode otherDonation = responseJson(mockMvc.perform(post(
                                "/api/bagislar")
                        .header("Authorization", bearer(otherDonor.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "tutar", 1,
                                "kampanyaId", campaignId,
                                "cuzdanId", otherDonorWallet.getId(),
                                "paraBirimi", "ETH"))))
                .andExpect(status().isCreated())
                .andReturn());
        mockMvc.perform(get(
                        "/api/blockchain/islemler/bagis/{bagisId}",
                        otherDonation.path("id").asLong())
                        .header("Authorization", bearer(donor.token())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(
                        "/api/bagislar/{id}/blockchain-dogrula", donationId)
                        .header("Authorization", bearer(donor.token()))
                        .queryParam("transactionHash", "invalid-hash"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/bagislar/{id}/blockchain-var-mi", donationId)
                        .header("Authorization", bearer(donor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(false));

        mockMvc.perform(get("/api/denetim-kayitlari")
                        .header("Authorization",
                                bearer(administrator.token()))
                        .queryParam("page", "0")
                        .queryParam("size", "20"))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void registrationValidationReturnsStructuredBadRequest()
            throws Exception {
        mockMvc.perform(post("/api/kullanicilar/kayit")
                        .contentType("application/json")
                        .content("""
                                {
                                  "ad": "",
                                  "soyad": "",
                                  "email": "not-an-email",
                                  "cuzdanAdresi": "invalid",
                                  "agAdi": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.durum").value(400))
                .andExpect(jsonPath("$.alanHatalari").isMap());
    }

    private long createCampaign(
            WalletSession manager,
            Kullanici managerUser) throws Exception {
        String start = LocalDateTime.now().minusMinutes(1).toString();
        String end = LocalDateTime.now().plusDays(2).toString();
        JsonNode campaign = responseJson(mockMvc.perform(post(
                                "/api/kampanyalar")
                        .header("Authorization", bearer(manager.token()))
                        .contentType("application/json")
                        .content(json(Map.of(
                                "baslik", "E2E campaign " + UUID.randomUUID(),
                                "aciklama", "Automated campaign",
                                "hedefTutar", 100,
                                "paraBirimi", "ETH",
                                "kurumId", managerUser.getKurum().getId(),
                                "baslangicTarihi", start,
                                "bitisTarihi", end))))
                .andExpect(status().isCreated())
                .andReturn());
        long campaignId = campaign.path("id").asLong();
        assertTrue(campaignId > 0);
        return campaignId;
    }

    private void registerDonor(
            Credentials credentials,
            String email) throws Exception {
        mockMvc.perform(post("/api/kullanicilar/kayit")
                        .contentType("application/json")
                        .content(json(Map.of(
                                "ad", "E2E",
                                "soyad", "Donor",
                                "email", email,
                                "telefon", "+905551112233",
                                "cuzdanAdresi", credentials.getAddress(),
                                "agAdi", "sepolia"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("BAGISCI"));
    }

    private WalletSession login(
            Credentials credentials,
            boolean verifyWrongSignatureFirst,
            boolean verifyReplayRejected) throws Exception {
        String walletAddress = credentials.getAddress();
        JsonNode challenge = responseJson(mockMvc.perform(post(
                                "/api/auth/wallet/nonce")
                        .contentType("application/json")
                        .content(json(Map.of("walletAddress", walletAddress))))
                .andExpect(status().isOk())
                .andReturn());
        String message = challenge.path("message").asText();
        assertFalse(message.isBlank());

        if (verifyWrongSignatureFirst) {
            Credentials otherWallet = testCredentials();
            mockMvc.perform(post("/api/auth/wallet/verify")
                            .contentType("application/json")
                            .content(json(Map.of(
                                    "walletAddress", walletAddress,
                                    "signature", sign(otherWallet, message),
                                    "message", message))))
                    .andExpect(status().isUnauthorized());
        }

        String signature = sign(credentials, message);
        JsonNode tokenResponse = responseJson(mockMvc.perform(post(
                                "/api/auth/wallet/verify")
                        .contentType("application/json")
                        .content(json(Map.of(
                                "walletAddress", walletAddress,
                                "signature", signature,
                                "message", message))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn());
        String token = tokenResponse.path("token").asText();

        if (verifyReplayRejected) {
            mockMvc.perform(post("/api/auth/wallet/verify")
                            .contentType("application/json")
                            .content(json(Map.of(
                                    "walletAddress", walletAddress,
                                    "signature", signature,
                                    "message", message))))
                    .andExpect(status().isUnauthorized());
        }

        return new WalletSession(walletAddress, token);
    }

    private void createSystemAdministrator(Credentials credentials) {
        Kullanici admin = new Kullanici();
        admin.setAd("E2E");
        admin.setSoyad("Administrator");
        admin.setEmail(uniqueEmail("admin"));
        admin.setRol(KullaniciRol.SISTEM_YONETICISI);
        admin.setHesapDurumu(HesapDurumu.AKTIF);
        admin = kullaniciRepository.saveAndFlush(admin);

        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(credentials.getAddress());
        wallet.setAgAdi("sepolia");
        wallet.setDurum(CuzdanDurumu.DOGRULANMADI);
        wallet.setKullanici(admin);
        cuzdanRepository.saveAndFlush(wallet);
    }

    private void assertExpiredTokenRejected(String walletAddress)
            throws Exception {
        long now = System.currentTimeMillis();
        String expiredToken = Jwts.builder()
                .subject(walletAddress)
                .claim("rol", KullaniciRol.BAGISCI.name())
                .issuedAt(new java.util.Date(now - 120_000))
                .expiration(new java.util.Date(now - 60_000))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(
                        jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/kullanicilar/profil")
                        .header("Authorization", bearer(expiredToken)))
                .andExpect(status().isUnauthorized());
    }

    private Credentials testCredentials() throws Exception {
        return Credentials.create(Keys.createEcKeyPair());
    }

    private String sign(Credentials credentials, String message) {
        Sign.SignatureData signature = Sign.signPrefixedMessage(
                message.getBytes(StandardCharsets.UTF_8),
                credentials.getEcKeyPair());
        byte[] signatureBytes = new byte[65];
        System.arraycopy(signature.getR(), 0, signatureBytes, 0, 32);
        System.arraycopy(signature.getS(), 0, signatureBytes, 32, 32);
        signatureBytes[64] = signature.getV()[0];
        return Numeric.toHexString(signatureBytes);
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.test";
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode responseJson(MvcResult result) throws Exception {
        return objectMapper.readTree(
                result.getResponse().getContentAsString());
    }

    private boolean containsId(JsonNode array, long id) {
        if (!array.isArray()) {
            return false;
        }
        for (JsonNode item : array) {
            if (item.path("id").asLong() == id) {
                return true;
            }
        }
        return false;
    }

    private record WalletSession(String walletAddress, String token) {
    }
}
