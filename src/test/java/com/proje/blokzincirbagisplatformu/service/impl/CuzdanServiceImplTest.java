package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.request.CuzdanEkleRequest;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CuzdanServiceImplTest {

    private static final String LOGIN_WALLET =
            "0x1111111111111111111111111111111111111111";
    private static final String NEW_WALLET =
            "0x2222222222222222222222222222222222222222";
    private static final long OWNER_ID = 10L;
    private static final long OTHER_USER_ID = 20L;

    @Mock
    private CuzdanRepository cuzdanRepository;

    @Mock
    private KullaniciRepository kullaniciRepository;

    @Mock
    private JwtService jwtService;

    private CuzdanServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CuzdanServiceImpl(
                cuzdanRepository,
                kullaniciRepository,
                jwtService
        );
        lenient().when(cuzdanRepository
                .findByCuzdanAdresiIgnoreCaseForUpdate(any()))
                .thenAnswer(invocation -> cuzdanRepository
                        .findByCuzdanAdresiIgnoreCase(invocation.getArgument(0)));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void regularUserCanAddWalletToOwnAccount() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        Cuzdan loginWallet = wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANDI);
        Kullanici target = user(OWNER_ID, KullaniciRol.BAGISCI);

        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(loginWallet));
        when(kullaniciRepository.findById(OWNER_ID))
                .thenReturn(Optional.of(target));
        when(cuzdanRepository.existsByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(false);
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Cuzdan saved = service.cuzdanEkle(
                OWNER_ID,
                new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                LOGIN_WALLET
        );

        assertEquals(NEW_WALLET, saved.getCuzdanAdresi());
        assertEquals(target, saved.getKullanici());
        assertEquals(CuzdanDurumu.DOGRULANMADI, saved.getDurum());
        verify(cuzdanRepository).save(saved);
    }

    @Test
    void regularUserCannotAddWalletToAnotherAccount() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANDI)
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> service.cuzdanEkle(
                        OTHER_USER_ID,
                        new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                        LOGIN_WALLET
                )
        );

        verify(kullaniciRepository, never()).findById(OTHER_USER_ID);
        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void systemAdministratorCanAddWalletToAnotherAccount() {
        Kullanici administrator =
                user(OWNER_ID, KullaniciRol.SISTEM_YONETICISI);
        Kullanici target = user(OTHER_USER_ID, KullaniciRol.BAGISCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, administrator, CuzdanDurumu.DOGRULANDI)
                ));
        when(kullaniciRepository.findById(OTHER_USER_ID))
                .thenReturn(Optional.of(target));
        when(cuzdanRepository.existsByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(false);
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Cuzdan saved = service.cuzdanEkle(
                OTHER_USER_ID,
                new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                LOGIN_WALLET
        );

        assertEquals(target, saved.getKullanici());
        assertEquals(CuzdanDurumu.DOGRULANMADI, saved.getDurum());
        verify(cuzdanRepository).save(saved);
    }

    @Test
    void auditorCannotAddWalletToOwnAccount() {
        Kullanici auditor = user(OWNER_ID, KullaniciRol.DENETCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, auditor, CuzdanDurumu.DOGRULANDI)
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> service.cuzdanEkle(
                        OWNER_ID,
                        new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                        LOGIN_WALLET
                )
        );

        verify(kullaniciRepository, never()).findById(OWNER_ID);
        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void regularUserCannotListAllWallets() {
        authenticate(wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        ));

        assertThrows(AccessDeniedException.class, service::tumunuGetir);
        verify(cuzdanRepository, never()).findAll();
    }

    @Test
    void regularUserCanReadOnlyOwnWalletsByUserId() {
        Cuzdan ownWallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        authenticate(ownWallet);
        when(cuzdanRepository.findByKullanici_Id(OWNER_ID))
                .thenReturn(Arrays.asList(ownWallet));

        assertEquals(
                Arrays.asList(ownWallet),
                service.kullaniciIdIleGetir(OWNER_ID)
        );
        assertThrows(
                AccessDeniedException.class,
                () -> service.kullaniciIdIleGetir(OTHER_USER_ID)
        );
        verify(cuzdanRepository, never())
                .findByKullanici_Id(OTHER_USER_ID);
    }

    @Test
    void regularUserCannotRetrieveAnotherUsersWalletByIdOrAddress() {
        Cuzdan loginWallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        Cuzdan otherWallet = wallet(
                NEW_WALLET,
                user(OTHER_USER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        authenticate(loginWallet);
        when(cuzdanRepository.findById(1L))
                .thenReturn(Optional.of(otherWallet));
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(Optional.of(otherWallet));

        Assertions.assertTrue(service.idIleGetir(1L).isEmpty());
        Assertions.assertTrue(service.adreseGoreBul(NEW_WALLET).isEmpty());
    }

    @Test
    void auditorCanListAllWallets() {
        Cuzdan auditorWallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.DENETCI),
                CuzdanDurumu.DOGRULANDI
        );
        Cuzdan otherWallet = wallet(
                NEW_WALLET,
                user(OTHER_USER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        authenticate(auditorWallet);
        when(cuzdanRepository.findAll())
                .thenReturn(Arrays.asList(auditorWallet, otherWallet));

        assertEquals(
                Arrays.asList(auditorWallet, otherWallet),
                service.tumunuGetir()
        );
    }

    @Test
    void unverifiedLoginWalletIsRejected() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANMADI)
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> service.cuzdanEkle(
                        OWNER_ID,
                        new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                        LOGIN_WALLET
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void inactiveAccountIsRejected() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        owner.setHesapDurumu(HesapDurumu.PASIF);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANDI)
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> service.cuzdanEkle(
                        OWNER_ID,
                        new CuzdanEkleRequest(NEW_WALLET, "Ethereum"),
                        LOGIN_WALLET
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void nonceCannotBeCreatedForCancelledWallet() {
        Cuzdan wallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.IPTAL
        );
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.nonceOlustur(LOGIN_WALLET)
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void nonceCannotBeCreatedForInactiveUser() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        owner.setHesapDurumu(HesapDurumu.PASIF);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(
                        wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANMADI)
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.nonceOlustur(LOGIN_WALLET)
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void signatureVerificationRejectsCancelledWallet() {
        Cuzdan wallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.IPTAL
        );
        wallet.setNonce("valid-nonce");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.imzaDogrulaVeTokenUret(
                        LOGIN_WALLET,
                        "valid-nonce",
                        "invalid-signature"
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void signatureVerificationRejectsInactiveUser() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        owner.setHesapDurumu(HesapDurumu.PASIF);
        Cuzdan wallet = wallet(
                LOGIN_WALLET,
                owner,
                CuzdanDurumu.DOGRULANMADI
        );
        wallet.setNonce("valid-nonce");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.imzaDogrulaVeTokenUret(
                        LOGIN_WALLET,
                        "valid-nonce",
                        "invalid-signature"
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void signatureVerificationRejectsMessageContainingNonceWithExtraText() {
        Credentials credentials = testCredentials();
        String walletAddress = walletAddress(credentials);
        String nonce = "stored-nonce";
        String alteredMessage = nonce + " extra text";
        Cuzdan wallet = wallet(
                walletAddress,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANMADI
        );
        wallet.setNonce(nonce);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(walletAddress))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.imzaDogrulaVeTokenUret(
                        walletAddress,
                        alteredMessage,
                        signMessage(credentials, alteredMessage)
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void signatureVerificationAcceptsExactNonceAndClearsIt() {
        Credentials credentials = testCredentials();
        String walletAddress = walletAddress(credentials);
        String nonce = "stored-nonce";
        Cuzdan wallet = wallet(
                walletAddress,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANMADI
        );
        wallet.setNonce(nonce);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(walletAddress))
                .thenReturn(Optional.of(wallet));
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(walletAddress, KullaniciRol.BAGISCI))
                .thenReturn("test-jwt");

        String token = service.imzaDogrulaVeTokenUret(
                walletAddress,
                nonce,
                signMessage(credentials, nonce)
        );

        assertEquals("test-jwt", token);
        assertEquals(CuzdanDurumu.DOGRULANDI, wallet.getDurum());
        Assertions.assertNull(wallet.getNonce());
        Assertions.assertNull(wallet.getNonceOlusturmaTarihi());
        verify(cuzdanRepository).save(wallet);
    }

    @Test
    void signatureVerificationRejectsExpiredNonce() {
        Credentials credentials = testCredentials();
        String walletAddress = walletAddress(credentials);
        String nonce = "expired-nonce";
        Cuzdan wallet = wallet(
                walletAddress,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANMADI
        );
        wallet.setNonce(nonce);
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now().minusMinutes(6));
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(walletAddress))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.imzaDogrulaVeTokenUret(
                        walletAddress,
                        nonce,
                        signMessage(credentials, nonce)
                )
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void authenticatedUserCannotRequestNonceForAnotherUsersWallet() {
        Cuzdan loginWallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        Cuzdan otherWallet = wallet(
                NEW_WALLET,
                user(OTHER_USER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANMADI
        );
        authenticate(loginWallet);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(Optional.of(otherWallet));

        assertThrows(
                AccessDeniedException.class,
                () -> service.nonceOlustur(NEW_WALLET)
        );

        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void cancellingWalletViaStatusUpdateClearsNonceAndVerification() {
        Cuzdan wallet = wallet(
                LOGIN_WALLET,
                user(OWNER_ID, KullaniciRol.BAGISCI),
                CuzdanDurumu.DOGRULANDI
        );
        wallet.setId(99L);
        wallet.setNonce("active-nonce");
        wallet.setNonceOlusturmaTarihi(LocalDateTime.now());
        wallet.setDogrulamaTarihi(LocalDateTime.now());
        when(cuzdanRepository.findById(99L)).thenReturn(Optional.of(wallet));
        when(cuzdanRepository.save(any(Cuzdan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Cuzdan updated = service.durumGuncelle(99L, CuzdanDurumu.IPTAL);

        assertEquals(CuzdanDurumu.IPTAL, updated.getDurum());
        Assertions.assertNull(updated.getDogrulamaTarihi());
        Assertions.assertNull(updated.getNonce());
        Assertions.assertNull(updated.getNonceOlusturmaTarihi());
    }

    private void authenticate(Cuzdan wallet) {
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(
                wallet.getCuzdanAdresi()
        )).thenReturn(Optional.of(wallet));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        wallet.getCuzdanAdresi(),
                        null,
                        java.util.List.of()
                )
        );
    }

    private static Credentials testCredentials() {
        return Credentials.create(
                "0000000000000000000000000000000000000000000000000000000000000001"
        );
    }

    @Test
    void sameUserCanReuseOwnExistingWalletWithoutDuplicateError() {
        Kullanici owner = user(OWNER_ID, KullaniciRol.BAGISCI);
        Cuzdan existingWallet = wallet(LOGIN_WALLET, owner, CuzdanDurumu.DOGRULANDI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(existingWallet));
        when(kullaniciRepository.findById(OWNER_ID))
                .thenReturn(Optional.of(owner));
        when(cuzdanRepository.existsByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(true);

        Cuzdan result = service.cuzdanEkle(
                OWNER_ID,
                new CuzdanEkleRequest(LOGIN_WALLET, "Sepolia"),
                LOGIN_WALLET
        );

        assertEquals(existingWallet, result);
        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    @Test
    void differentUserCannotAddAlreadyRegisteredWallet() {
        Kullanici caller = user(OWNER_ID, KullaniciRol.BAGISCI);
        Kullanici anotherUser = user(OTHER_USER_ID, KullaniciRol.BAGISCI);
        Cuzdan existingOtherWallet = wallet(NEW_WALLET, anotherUser, CuzdanDurumu.DOGRULANDI);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(LOGIN_WALLET))
                .thenReturn(Optional.of(wallet(LOGIN_WALLET, caller, CuzdanDurumu.DOGRULANDI)));
        when(kullaniciRepository.findById(OWNER_ID))
                .thenReturn(Optional.of(caller));
        when(cuzdanRepository.existsByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(true);
        when(cuzdanRepository.findByCuzdanAdresiIgnoreCase(NEW_WALLET))
                .thenReturn(Optional.of(existingOtherWallet));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.cuzdanEkle(
                        OWNER_ID,
                        new CuzdanEkleRequest(NEW_WALLET, "Sepolia"),
                        LOGIN_WALLET
                )
        );
        verify(cuzdanRepository, never()).save(any(Cuzdan.class));
    }

    private static String walletAddress(Credentials credentials) {
        return "0x" + Keys.getAddress(credentials.getEcKeyPair().getPublicKey());
    }

    private static String signMessage(Credentials credentials, String message) {
        byte[] messageBytes = message.getBytes(StandardCharsets.UTF_8);
        Sign.SignatureData signature =
                Sign.signPrefixedMessage(messageBytes, credentials.getEcKeyPair());
        byte[] signatureBytes = new byte[65];
        System.arraycopy(signature.getR(), 0, signatureBytes, 0, 32);
        System.arraycopy(signature.getS(), 0, signatureBytes, 32, 32);
        signatureBytes[64] = signature.getV()[0];
        return Numeric.toHexString(signatureBytes);
    }

    private static Kullanici user(Long id, KullaniciRol role) {
        Kullanici user = new Kullanici();
        user.setId(id);
        user.setRol(role);
        user.setHesapDurumu(HesapDurumu.AKTIF);
        return user;
    }

    private static Cuzdan wallet(
            String address,
            Kullanici owner,
            CuzdanDurumu status
    ) {
        Cuzdan wallet = new Cuzdan();
        wallet.setCuzdanAdresi(address);
        wallet.setKullanici(owner);
        wallet.setDurum(status);
        return wallet;
    }
}
