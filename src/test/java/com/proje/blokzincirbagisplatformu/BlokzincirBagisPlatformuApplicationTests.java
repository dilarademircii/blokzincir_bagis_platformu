package com.proje.blokzincirbagisplatformu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.expression.ExpressionParser;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.proje.blokzincirbagisplatformu.dto.request.BagisRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KampanyaRequest;
import com.proje.blokzincirbagisplatformu.dto.request.HarcamaOnayRequest;
import com.proje.blokzincirbagisplatformu.dto.request.HarcamaRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KurumBasvuruKararRequest;
import com.proje.blokzincirbagisplatformu.dto.request.KurumRequest;
import com.proje.blokzincirbagisplatformu.model.Bagis;
import com.proje.blokzincirbagisplatformu.model.BlockchainEvent;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Harcama;
import com.proje.blokzincirbagisplatformu.model.KanitBelgesi;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.model.enums.BagisDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BelgeTuru;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HarcamaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KampanyaDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.OnayKarari;
import com.proje.blokzincirbagisplatformu.repository.BagisRepository;
import com.proje.blokzincirbagisplatformu.repository.BildirimRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainEventRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.DenetimKaydiRepository;
import com.proje.blokzincirbagisplatformu.repository.HarcamaRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KampanyaRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import com.proje.blokzincirbagisplatformu.support.TestDatabaseProperties;
import com.proje.blokzincirbagisplatformu.service.BagisService;
import com.proje.blokzincirbagisplatformu.service.DenetimSorguService;
import com.proje.blokzincirbagisplatformu.service.HarcamaOnayService;
import com.proje.blokzincirbagisplatformu.service.HarcamaService;
import com.proje.blokzincirbagisplatformu.service.HarcamaBlockchainService;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import com.proje.blokzincirbagisplatformu.service.KampanyaService;
import com.proje.blokzincirbagisplatformu.service.KurumService;
import com.proje.blokzincirbagisplatformu.service.RaporSorguService;
import org.springframework.data.domain.PageRequest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BlokzincirBagisPlatformuApplicationTests {

    @DynamicPropertySource
    static void configureDedicatedTestDatabase(
            DynamicPropertyRegistry registry) {
        TestDatabaseProperties.register(registry);
    }

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void verifyDedicatedDatabase() {
        TestDatabaseProperties.assertDedicatedDatabase(jdbcTemplate);
    }

    @Autowired
    private KullaniciRepository kullaniciRepository;

    @Autowired
    private CuzdanRepository cuzdanRepository;

    @Autowired
    private TedarikciRepository tedarikciRepository;

    @Autowired
    private BildirimRepository bildirimRepository;

    @Autowired
    private BlockchainEventRepository blockchainEventRepository;

    @Autowired
    private BlockchainIslemRepository blockchainIslemRepository;

    @Autowired
    private DenetimKaydiRepository denetimKaydiRepository;

    @Autowired
    private KampanyaRepository kampanyaRepository;

    @Autowired
    private BagisRepository bagisRepository;

    @Autowired
    private HarcamaRepository harcamaRepository;

    @Autowired
    private KanitBelgesiRepository kanitBelgesiRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private KurumService kurumService;

    @Autowired
    private KampanyaService kampanyaService;

    @Autowired
    private BagisService bagisService;

    @Autowired
    private HarcamaService harcamaService;

    @Autowired
    private HarcamaOnayService harcamaOnayService;

    @Autowired
    private RaporSorguService raporSorguService;

    @Autowired
    private DenetimSorguService denetimSorguService;

    @Test
    void contextLoads() {
    }

    @Test
    void openApiPublishesBearerAndAnonymousWalletLogin() throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        com.fasterxml.jackson.databind.JsonNode openApi =
                new com.fasterxml.jackson.databind.ObjectMapper()
                        .readTree(document);

        assertEquals("bearer", openApi.at(
                "/components/securitySchemes/bearerAuth/scheme").asText());
        assertFalse(openApi.at(
                "/paths/~1api~1auth~1wallet~1nonce/post/security")
                .isMissingNode());
        assertEquals(0, openApi.at(
                "/paths/~1api~1auth~1wallet~1nonce/post/security")
                .size());
        assertEquals("hasRole('SISTEM_YONETICISI')",
                openApi.at("/paths/~1api~1kullanicilar/get/"
                        + "x-required-authorization").asText());
    }
    @Test
    void apiContractDocumentsEveryOpenApiOperation() throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        com.fasterxml.jackson.databind.JsonNode paths =
                new com.fasterxml.jackson.databind.ObjectMapper()
                        .readTree(document)
                        .path("paths");

        String apiContract = Files.readString(
                Path.of("API_ENDPOINTS.md"));

        Matcher rows = Pattern.compile(
                        "\\|\\s*(GET|POST|PUT|PATCH|DELETE)\\s*\\|\\s*`([^`]+)`"
                                + "\\s*\\|[^|]*\\|\\s*([^|]+)\\|")
                .matcher(apiContract);

        Pattern roleNames = Pattern.compile("['\"]([A-Z_]+)['\"]");

        int documentedOperations = 0;
        List<String> accessMismatches = new java.util.ArrayList<>();

        while (rows.find()) {
            String method = rows.group(1).toLowerCase();
            String path = rows.group(2).split("\\?", 2)[0]
                    .replaceAll("/$", "");
            String documentedAccess = rows.group(3);

            String jsonPointer = "/" + path.replace("/", "~1");

            assertFalse(paths.at(jsonPointer).isMissingNode(),
                    "OpenAPI path missing from API_ENDPOINTS.md: " + path);

            assertFalse(paths.at(jsonPointer + "/" + method).isMissingNode(),
                    "OpenAPI method missing from API_ENDPOINTS.md: "
                            + method + " " + path);

            String policy = paths.at(jsonPointer + "/" + method
                    + "/x-required-authorization").asText();

            Matcher roles = roleNames.matcher(policy);

            while (roles.find()) {
                if (!documentedAccess.contains(roles.group(1))) {
                    accessMismatches.add(method.toUpperCase() + " " + path
                            + " omits " + roles.group(1));
                }
            }

            documentedOperations++;
        }

        assertEquals(151, documentedOperations);
        assertTrue(accessMismatches.isEmpty(),
                String.join("; ", accessMismatches));
    }
    @Test
    void everyProtectedOpenApiOperationRejectsAnonymousRequests()
            throws Exception {

        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        com.fasterxml.jackson.databind.JsonNode paths =
                new com.fasterxml.jackson.databind.ObjectMapper()
                        .readTree(document)
                        .path("paths");

        List<String> methods = List.of(
                "get", "post", "put", "patch", "delete");

        List<String> anonymousOperations = List.of(
                "POST /api/auth/wallet/nonce",
                "POST /api/auth/wallet/verify",
                "POST /api/kullanicilar/kayit",
                "GET /api/kampanyalar",
                "GET /api/kampanyalar/{id}");

        int operations = 0;
        int protectedOperations = 0;

        List<String> expenseBlockchainOperations = List.of(
                "GET /api/harcamalar/{id}/blockchain/proposal",
                "GET /api/harcamalar/{id}/blockchain/approval",
                "POST /api/harcamalar/{id}/blockchain/confirm");

        List<String> observedExpenseBlockchainOperations =
                new java.util.ArrayList<>();
        boolean observedWalletRestoreOperation = false;

        var pathEntries = paths.fields();

        while (pathEntries.hasNext()) {
            var pathEntry = pathEntries.next();
            String path = pathEntry.getKey();

            if (!path.startsWith("/api/")) {
                continue;
            }

            for (String method : methods) {
                if (pathEntry.getValue().path(method).isMissingNode()) {
                    continue;
                }

                String operation = method.toUpperCase() + " " + path;
                operations++;

                if (anonymousOperations.contains(operation)) {
                    continue;
                }

                if (expenseBlockchainOperations.contains(operation)) {
                    observedExpenseBlockchainOperations.add(operation);
                }
                if ("PATCH /api/cuzdanlar/{id}/geri-yukle".equals(operation)) {
                    observedWalletRestoreOperation = true;
                }

                String concretePath = path.replaceAll("\\{[^/]+}", "1");

                var result = mockMvc.perform(
                                org.springframework.test.web.servlet.request.
                                        MockMvcRequestBuilders.request(
                                                HttpMethod.valueOf(method.toUpperCase()),
                                                concretePath))
                        .andReturn();

                assertEquals(
                        401,
                        result.getResponse().getStatus(),
                        "Kimlik doğrulaması olmadan beklenen 401 dönmedi. "
                                + "İstek: " + operation
                                + " | Gerçek durum: "
                                + result.getResponse().getStatus()
                                + " | Yanıt: "
                                + result.getResponse().getContentAsString()
                );

                protectedOperations++;
            }
        }

        assertEquals(151, operations);
        assertEquals(146, protectedOperations);
        assertTrue(observedWalletRestoreOperation);

        mockMvc.perform(get("/api/kampanyalar"))
                .andExpect(status().isOk());

        assertEquals(expenseBlockchainOperations.size(),
                observedExpenseBlockchainOperations.size());
    }
    @Test
    void everyExplicitEndpointRolePolicyIsEvaluatedForAllFourRoles()
            throws Exception {
        String document = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        com.fasterxml.jackson.databind.JsonNode paths =
                new com.fasterxml.jackson.databind.ObjectMapper()
                        .readTree(document)
                        .path("paths");
        DefaultMethodSecurityExpressionHandler handler =
                new DefaultMethodSecurityExpressionHandler();
        ExpressionParser parser = handler.getExpressionParser();
        var methodInvocation = org.mockito.Mockito.mock(
                org.aopalliance.intercept.MethodInvocation.class);
        org.mockito.Mockito.when(methodInvocation.getThis()).thenReturn(this);
        org.mockito.Mockito.when(methodInvocation.getMethod()).thenReturn(
                getClass().getDeclaredMethod("contextLoads"));
        org.mockito.Mockito.when(methodInvocation.getArguments())
                .thenReturn(new Object[0]);
        List<String> roles = List.of(
                "BAGISCI",
                "KURUM_YONETICISI",
                "SISTEM_YONETICISI",
                "DENETCI");
        Pattern roleNames = Pattern.compile("['\"]([A-Z_]+)['\"]");
        int policyCount = 0;

        var pathEntries = paths.fields();
        while (pathEntries.hasNext()) {
            var pathEntry = pathEntries.next();
            for (String method : List.of(
                    "get", "post", "put", "patch", "delete")) {
                var operation = pathEntry.getValue().path(method);
                String policy = operation
                        .path("x-required-authorization").asText();
                if (policy.isBlank()) {
                    continue;
                }

                java.util.Set<String> allowedRoles =
                        new java.util.HashSet<>();
                Matcher roleMatcher = roleNames.matcher(policy);
                while (roleMatcher.find()) {
                    allowedRoles.add(roleMatcher.group(1));
                }
                assertFalse(allowedRoles.isEmpty(),
                        "Unrecognized role policy: " + policy);
                policyCount++;

                for (String role : roles) {
                    var authentication =
                            new UsernamePasswordAuthenticationToken(
                                    "role-matrix",
                                    null,
                                    List.of(new SimpleGrantedAuthority(
                                            "ROLE_" + role)));
                    Boolean actual = parser.parseExpression(policy)
                            .getValue(
                                    handler.createEvaluationContext(
                                            authentication,
                                            methodInvocation),
                                    Boolean.class);
                    assertEquals(allowedRoles.contains(role), actual,
                            method.toUpperCase() + " "
                                    + pathEntry.getKey() + " for " + role);
                }
            }
        }

        assertTrue(policyCount > 0);
    }

    @Test
    void postgresFlywaySchemaIsAtVersionFourteenWithExpectedColumns() {
        String currentVersion = jdbcTemplate.queryForObject("""
                SELECT version
                FROM flyway_schema_history
                WHERE success = TRUE
                ORDER BY installed_rank DESC
                LIMIT 1
                """, String.class);

        assertEquals("14", currentVersion);
        assertEquals(11, jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND (table_name, column_name) IN (
                    ('tedarikciler', 'kurum_id'),
                    ('bildirimler', 'olay_anahtari'),
                    ('denetim_kayitlari', 'olay_anahtari'),
                    ('admin_bootstrap_state', 'id'),
                    ('admin_bootstrap_state', 'consumed'),
                    ('admin_bootstrap_state', 'hedef_cuzdan_adresi'),
                    ('admin_bootstrap_state', 'nonce'),
                    ('admin_bootstrap_state', 'challenge_olusturulma_tarihi'),
                    ('admin_bootstrap_state', 'challenge_sona_erme_tarihi'),
                    ('blockchain_expense_scan_cursor', 'chain_id'),
                    ('blockchain_expense_scan_cursor', 'last_scanned_block')
                  )
                """, Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM pg_catalog.pg_constraint pk
                JOIN pg_catalog.pg_class tbl
                  ON tbl.oid = pk.conrelid
                JOIN pg_catalog.pg_namespace ns
                  ON ns.oid = tbl.relnamespace
                WHERE ns.nspname = 'public'
                  AND tbl.relname = 'blockchain_expense_scan_cursor'
                  AND pk.contype = 'p'
                """, Integer.class));
    }

    @Test
    @Transactional
    void supplierStatusEndpointUsesCurrentDatabaseRoleNotJwtRole()
            throws Exception {
        Tedarikci supplier = new Tedarikci();
        supplier.setFirmaAdi("Role matrix " + UUID.randomUUID());
        supplier.setAktif(true);
        supplier = tedarikciRepository.saveAndFlush(supplier);

        for (KullaniciRol role : List.of(
                KullaniciRol.BAGISCI,
                KullaniciRol.KURUM_YONETICISI,
                KullaniciRol.DENETCI)) {
            String wallet = createIdentity(
                    role, HesapDurumu.AKTIF, CuzdanDurumu.DOGRULANDI);
            String token = jwtService.generateToken(
                    wallet, KullaniciRol.SISTEM_YONETICISI);
            mockMvc.perform(org.springframework.test.web.servlet.request.
                            MockMvcRequestBuilders.patch(
                                    "/api/tedarikciler/{id}/durum",
                                    supplier.getId())
                            .queryParam("aktif", "false")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            assertTrue(tedarikciRepository.findById(supplier.getId())
                    .orElseThrow().getAktif());
        }

        String administratorWallet = createIdentity(
                KullaniciRol.SISTEM_YONETICISI,
                HesapDurumu.AKTIF,
                CuzdanDurumu.DOGRULANDI);
        String staleDonorToken = jwtService.generateToken(
                administratorWallet, KullaniciRol.BAGISCI);
        mockMvc.perform(org.springframework.test.web.servlet.request.
                        MockMvcRequestBuilders.patch(
                                "/api/tedarikciler/{id}/durum",
                                supplier.getId())
                        .queryParam("aktif", "false")
                        .header("Authorization", "Bearer " + staleDonorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aktif").value(false));

        String inactiveAdminWallet = createIdentity(
                KullaniciRol.SISTEM_YONETICISI,
                HesapDurumu.PASIF,
                CuzdanDurumu.DOGRULANDI);
        String activeToken = jwtService.generateToken(
                inactiveAdminWallet, KullaniciRol.SISTEM_YONETICISI);
        mockMvc.perform(get("/api/tedarikciler")
                        .header("Authorization", "Bearer " + activeToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void postgresRegistrationInstitutionApprovalCampaignAndDonationFlow()
            throws Exception {
        String applicantEmail = "workflow-" + UUID.randomUUID()
                + "@example.test";
        String applicantWallet = "0x00000000"
                + UUID.randomUUID().toString().replace("-", "");
        String registrationRequest = """
                {
                  "ad": "Workflow",
                  "soyad": "Applicant",
                  "email": "%s",
                  "telefon": "+905551112233",
                  "cuzdanAdresi": "%s",
                  "agAdi": "sepolia"
                }
                """.formatted(applicantEmail, applicantWallet);
        mockMvc.perform(post("/api/kullanicilar/kayit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationRequest))
                .andExpect(status().isCreated());

        Kullanici applicant = kullaniciRepository
                .findByEmailIgnoreCase(applicantEmail).orElseThrow();
        Cuzdan applicantWalletRecord = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(applicantWallet).orElseThrow();
        applicantWalletRecord.setDurum(CuzdanDurumu.DOGRULANDI);
        cuzdanRepository.saveAndFlush(applicantWalletRecord);

        String adminWallet = createIdentity(
                KullaniciRol.SISTEM_YONETICISI,
                HesapDurumu.AKTIF,
                CuzdanDurumu.DOGRULANDI);
        var application = kurumService.kurumBasvurusuOlustur(
                new KurumRequest(
                        "Workflow institution " + UUID.randomUUID(),
                        "WF" + UUID.randomUUID().toString()
                                .replace("-", "").substring(0, 16),
                        "Test address",
                        "+905551112233",
                        null,
                        "Isolated integration test"),
                applicantWallet);
        assertEquals(KurumBasvuruDurumu.BEKLEMEDE, application.getDurum());

        kurumService.basvuruKarariVer(
                application.getId(),
                new KurumBasvuruKararRequest(
                        KurumBasvuruDurumu.ONAYLANDI, null),
                adminWallet);
        applicant = kullaniciRepository.findById(applicant.getId())
                .orElseThrow();
        assertEquals(KullaniciRol.KURUM_YONETICISI, applicant.getRol());
        assertEquals(KurumBasvuruDurumu.ONAYLANDI,
                kurumService.basvuruDetayGetir(
                        application.getId(), applicantWallet).getDurum());

        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end = LocalDateTime.now().plusDays(2);
        var campaign = kampanyaService.kampanyaOlustur(
                new KampanyaRequest(
                        "Workflow campaign " + UUID.randomUUID(),
                        "Isolated test campaign",
                        new BigDecimal("100"),
                        "ETH",
                        applicant.getKurum().getId(),
                        start,
                        end),
                applicantWallet);
        assertEquals(KampanyaDurumu.TASLAK, campaign.getDurum());
        kampanyaService.onayaGonder(campaign.getId(), applicantWallet);
        kampanyaService.kampanyaKarariVer(
                campaign.getId(),
                new KampanyaKararRequest(KampanyaDurumu.AKTIF, null),
                adminWallet);
        campaign = kampanyaRepository.findById(campaign.getId()).orElseThrow();
        assertEquals(KampanyaDurumu.AKTIF, campaign.getDurum());

        String donorWallet = createIdentity(
                KullaniciRol.BAGISCI,
                HesapDurumu.AKTIF,
                CuzdanDurumu.DOGRULANDI);
        Cuzdan donorWalletRecord = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(donorWallet).orElseThrow();
        var donation = bagisService.bagisOlustur(
                donorWallet,
                new BagisRequest(
                        new BigDecimal("1"),
                        campaign.getId(),
                        donorWalletRecord.getId(),
                        "ETH"));
        assertEquals(BagisDurumu.BEKLEMEDE, donation.getDurum());

        // The fixture is already-confirmed test data; this sends no chain transaction.
        Bagis confirmedDonation = new Bagis();
        confirmedDonation.setTutar(new BigDecimal("100"));
        confirmedDonation.setParaBirimi("ETH");
        confirmedDonation.setDurum(BagisDurumu.BASARILI);
        confirmedDonation.setKampanya(campaign);
        confirmedDonation.setBagisci(donorWalletRecord.getKullanici());
        confirmedDonation.setCuzdan(donorWalletRecord);
        bagisRepository.saveAndFlush(confirmedDonation);

        Tedarikci supplier = new Tedarikci();
        supplier.setFirmaAdi("Workflow supplier " + UUID.randomUUID());
        supplier.setAktif(true);
        supplier.setKurum(applicant.getKurum());
        supplier.setCuzdanAdresi("0x5555555555555555555555555555555555555555");
        supplier = tedarikciRepository.saveAndFlush(supplier);
        Harcama expense = harcamaService.harcamaOlustur(
                new HarcamaRequest(
                        "Workflow expense",
                        "Isolated PostgreSQL expense",
                        new BigDecimal("5"),
                        "ETH",
                        campaign.getId(),
                        supplier.getId()),
                applicantWallet);
        assertEquals(HarcamaDurumu.BEKLEMEDE, expense.getDurum());

        harcamaOnayService.harcamaKarariVer(
                new HarcamaOnayRequest(
                        expense.getId(), OnayKarari.ONAYLANDI, "Approved"),
                adminWallet);
        assertEquals(HarcamaDurumu.ONAYLANDI,
                harcamaRepository.findById(expense.getId())
                        .orElseThrow().getDurum());

        assertThrows(IllegalArgumentException.class, () ->
                harcamaService.gerceklesmisOlarakIsaretle(
                        expense.getId(), applicantWallet));

        KanitBelgesi evidence = new KanitBelgesi();
        evidence.setDosyaAdi("integration-proof.pdf");
        evidence.setDosyaYolu("transactional-test-only");
        evidence.setDosyaHash(UUID.randomUUID().toString()
                .replace("-", "") + "00000000000000000000000000000000");
        evidence.setBelgeTuru(BelgeTuru.FATURA);
        evidence.setHarcama(expense);
        evidence.setYukleyen(applicant);
        kanitBelgesiRepository.saveAndFlush(evidence);

        String transactionHash = "0x" + "a".repeat(64);
        String blockHash = "0x" + "b".repeat(64);
        String expenseContract = "0x1111111111111111111111111111111111111111";
        BlockchainIslem operation = new BlockchainIslem();
        operation.setIslemTuru(BlockchainIslemTuru.HARCAMA);
        operation.setDurum(BlockchainIslemDurumu.ONAYLANDI);
        operation.setTransactionHash(transactionHash);
        operation.setChainId(HarcamaBlockchainService.SEPOLIA_CHAIN_ID);
        operation.setTutar(expense.getTutar());
        operation.setGonderenAdres(adminWallet);
        operation.setAliciAdres(expenseContract);
        operation.setHarcama(expense);
        operation.setBlokNumarasi(100L);
        operation.setBlokHash(blockHash);
        operation.setOnaylanmaTarihi(LocalDateTime.now());
        operation = blockchainIslemRepository.saveAndFlush(operation);

        BlockchainEvent expenseEvent = new BlockchainEvent();
        expenseEvent.setChainId(HarcamaBlockchainService.SEPOLIA_CHAIN_ID);
        expenseEvent.setTransactionHash(transactionHash);
        expenseEvent.setLogIndex(0L);
        expenseEvent.setEventAdi("ExpenseRecorded");
        expenseEvent.setBlokNumarasi(100L);
        expenseEvent.setBlockHash(blockHash);
        expenseEvent.setContractAddress(expenseContract);
        expenseEvent.setCanonical(true);
        expenseEvent.setIslendi(true);
        expenseEvent.setIslenmeTarihi(LocalDateTime.now());
        expenseEvent.setBlockchainIslem(operation);
        expenseEvent.setEventVerisi("""
                {"expenseId":"%d","campaignId":"%d","institutionId":"%d",
                 "recipient":"%s","amountWei":"5000000000000000000",
                 "evidenceHash":"0x%s","proposer":"%s","approver":"%s",
                 "recordedAt":"1000"}
                """.formatted(
                expense.getId(),
                campaign.getId(),
                applicant.getKurum().getId(),
                supplier.getCuzdanAdresi(),
                evidence.getDosyaHash(),
                applicantWallet,
                adminWallet));
        blockchainEventRepository.saveAndFlush(expenseEvent);

        harcamaService.gerceklesmisOlarakIsaretle(
                expense.getId(), applicantWallet);
        assertEquals(HarcamaDurumu.GERCEKLESTI,
                harcamaRepository.findById(expense.getId())
                        .orElseThrow().getDurum());

        assertTrue(bildirimRepository.findByOlayAnahtari(
                "KURUM_BASVURUSU_KARARI:" + application.getId()).isPresent());
        assertTrue(bildirimRepository.findByOlayAnahtari(
                "HARCAMA_KARARI:" + expense.getId()).isPresent());
        assertTrue(denetimKaydiRepository.findByVarlikTuruAndVarlikId(
                        "Kampanya", campaign.getId(), PageRequest.of(0, 20))
                .getContent().stream()
                .anyMatch(audit -> "KAMPANYA_ONAYLANDI".equals(
                        audit.getIslemTuru())));
        assertTrue(denetimKaydiRepository.findByVarlikTuruAndVarlikId(
                        "Harcama", expense.getId(), PageRequest.of(0, 20))
                .getContent().stream()
                .anyMatch(audit -> "HARCAMA_ONAYLANDI".equals(
                        audit.getIslemTuru())));

        var report = raporSorguService.ozetGetir(
                donorWallet, campaign.getId(), null, null);
        assertTrue(report.bagislar().stream()
                .anyMatch(row -> row.bekleyenSayisi() == 1L));
        assertTrue(report.harcamalar().isEmpty());

        String auditorWallet = createIdentity(
                KullaniciRol.DENETCI,
                HesapDurumu.AKTIF,
                CuzdanDurumu.DOGRULANDI);
        LocalDateTime auditStart = LocalDateTime.now().minusMinutes(5);
        LocalDateTime auditEnd = LocalDateTime.now().plusMinutes(5);
        var auditReport = denetimSorguService.filtrele(
                auditorWallet,
                auditStart,
                auditEnd,
                "KAMPANYA_OLUSTURULDU",
                applicant.getId(),
                "Kampanya",
                campaign.getId(),
                PageRequest.of(0, 10));
        assertFalse(auditReport.isEmpty());
    }

    @Test
    @Transactional
    void registrationCreatesUnverifiedWalletInPostgres() throws Exception {
        String email = "registration-" + UUID.randomUUID()
                + "@example.test";
        String walletAddress = "0x00000000"
                + UUID.randomUUID().toString().replace("-", "");
        String request = """
                {
                  "ad": "Integration",
                  "soyad": "Test",
                  "email": "%s",
                  "telefon": "+905551112233",
                  "cuzdanAdresi": "%s",
                  "agAdi": "sepolia"
                }
                """.formatted(email, walletAddress);

        mockMvc.perform(post("/api/kullanicilar/kayit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("BAGISCI"))
                .andExpect(jsonPath("$.hesapDurumu").value("AKTIF"));

        var user = kullaniciRepository.findByEmailIgnoreCase(email)
                .orElseThrow();
        var wallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(walletAddress)
                .orElseThrow();
        assertEquals(KullaniciRol.BAGISCI, user.getRol());
        assertEquals(user.getId(), wallet.getKullanici().getId());
        assertEquals(CuzdanDurumu.DOGRULANMADI, wallet.getDurum());
    }

    @Test
    void protectedEndpointReturnsJson401WithoutAuthentication()
            throws Exception {
        mockMvc.perform(get("/api/kullanicilar"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.durum").value(401))
                .andExpect(jsonPath("$.kod")
                        .value("KIMLIK_DOGRULANMADI"));
    }

    private String createIdentity(
            KullaniciRol role,
            HesapDurumu accountStatus,
            CuzdanDurumu walletStatus) {
        String walletAddress = "0x00000000"
                + UUID.randomUUID().toString().replace("-", "");
        Kullanici user = new Kullanici();
        user.setAd("Integration");
        user.setSoyad("Identity");
        user.setEmail("identity-" + UUID.randomUUID() + "@example.test");
        user.setRol(role);
        user.setHesapDurumu(accountStatus);
        user = kullaniciRepository.saveAndFlush(user);

        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(walletAddress);
        wallet.setAgAdi("sepolia");
        wallet.setDurum(walletStatus);
        wallet.setKullanici(user);
        cuzdanRepository.saveAndFlush(wallet);
        return walletAddress;
    }

}
