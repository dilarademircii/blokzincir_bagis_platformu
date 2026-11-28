
package com.proje.blokzincirbagisplatformu.service.impl;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import com.proje.blokzincirbagisplatformu.dto.request.CuzdanEkleRequest;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import com.proje.blokzincirbagisplatformu.service.CuzdanService;
import com.proje.blokzincirbagisplatformu.service.JwtService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import jakarta.persistence.EntityNotFoundException;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional
public class CuzdanServiceImpl extends TemelServiceImpl<Cuzdan>
        implements CuzdanService {

    private final CuzdanRepository cuzdanRepository;
    private final KullaniciRepository kullaniciRepository;
    private final JwtService jwtService;

    private final SecureRandom secureRandom = new SecureRandom();

    private static final int NONCE_GECERLILIK_DAKIKASI = 5;

    public CuzdanServiceImpl(
            CuzdanRepository cuzdanRepository,
            KullaniciRepository kullaniciRepository,
            JwtService jwtService
    ) {
        super(cuzdanRepository);
        this.cuzdanRepository = cuzdanRepository;
        this.kullaniciRepository = kullaniciRepository;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cuzdan> idIleGetir(Long id) {
        Kullanici girisYapanKullanici = authenticatedUser();
        return super.idIleGetir(id)
                .filter(cuzdan -> canReadAllWallets(girisYapanKullanici)
                        || Objects.equals(
                                girisYapanKullanici.getId(),
                                cuzdan.getKullanici().getId()
                        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cuzdan> tumunuGetir() {
        requireGlobalReadAccess();
        return super.tumunuGetir();
    }

    @Override
    public Cuzdan cuzdanEkle(
            Long kullaniciId,
            CuzdanEkleRequest request,
            String girisCuzdanAdresi
    ) {

        if (girisCuzdanAdresi == null || girisCuzdanAdresi.isBlank()) {
            throw new AccessDeniedException(
                    "Giriş yapan cüzdan adresi bulunamadı."
            );
        }

        Cuzdan girisCuzdani = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(girisCuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Giriş yapan cüzdan sistemde bulunamadı."
                ));

        Kullanici girisYapanKullanici = girisCuzdani.getKullanici();

        if (girisYapanKullanici == null
                || girisYapanKullanici.getHesapDurumu()
                != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif bir kullanıcı hesabı gereklidir."
            );
        }

        if (girisCuzdani.getDurum() != CuzdanDurumu.DOGRULANDI) {
            throw new AccessDeniedException(
                    "Cüzdan eklemek için giriş cüzdanı doğrulanmış olmalıdır."
            );
        }

        if (girisYapanKullanici.getRol() == null) {
            throw new AccessDeniedException(
                    "Giriş yapan kullanıcının rolü tanımlanmamış."
            );
        }

        if (girisYapanKullanici.getRol() == KullaniciRol.DENETCI) {
            throw new AccessDeniedException(
                    "Denetci rolu cuzdan kaydi olusturamaz."
            );
        }

        if (girisYapanKullanici.getRol() != KullaniciRol.SISTEM_YONETICISI
                && !Objects.equals(
                        girisYapanKullanici.getId(),
                        kullaniciId
                )) {
            throw new AccessDeniedException(
                    "Yalnızca kendi hesabınıza cüzdan ekleyebilirsiniz."
            );
        }

        Kullanici kullanici = kullaniciRepository.findById(kullaniciId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Kullanıcı bulunamadı. Kullanıcı ID: " + kullaniciId
                        )
                );

        String adres = request.cuzdanAdresi().trim();

        if (!adres.matches("^0x[0-9a-fA-F]{40}$")) {
            throw new IllegalArgumentException(
                    "Geçerli bir Ethereum cüzdan adresi girilmelidir."
            );
        }

        if (cuzdanRepository.existsByCuzdanAdresiIgnoreCase(adres)) {
            throw new IllegalArgumentException(
                    "Bu cüzdan adresi daha önce sisteme kaydedilmiş."
            );
        }

        Cuzdan cuzdan = new Cuzdan();

        cuzdan.setCuzdanAdresi(adres);
        cuzdan.setAgAdi(request.agAdi());
        cuzdan.setKullanici(kullanici);
        cuzdan.setDurum(CuzdanDurumu.DOGRULANMADI);

        return cuzdanRepository.save(cuzdan);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean cuzdanAdresiKayitliMi(String cuzdanAdresi) {
        requireGlobalReadAccess();
        return cuzdanRepository.existsByCuzdanAdresiIgnoreCase(cuzdanAdresi);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cuzdan> adreseGoreBul(String cuzdanAdresi) {
        Kullanici girisYapanKullanici = authenticatedUser();
        return cuzdanRepository.findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .filter(cuzdan -> canReadAllWallets(girisYapanKullanici)
                        || Objects.equals(
                                girisYapanKullanici.getId(),
                                cuzdan.getKullanici().getId()
                        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cuzdan> kullaniciIdIleGetir(Long kullaniciId) {
        requireUserOrGlobalAccess(kullaniciId);
        return cuzdanRepository.findByKullanici_Id(kullaniciId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cuzdan> kullaniciVeDurumIleGetir(
            Long kullaniciId,
            CuzdanDurumu durum
    ) {
        requireUserOrGlobalAccess(kullaniciId);
        return cuzdanRepository.findByKullanici_IdAndDurum(
                kullaniciId,
                durum
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Cuzdan> durumIleGetir(
            CuzdanDurumu durum,
            Pageable pageable
    ) {
        requireGlobalReadAccess();
        return cuzdanRepository.findByDurum(durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Cuzdan> agAdiIleGetir(
            String agAdi,
            Pageable pageable
    ) {
        requireGlobalReadAccess();
        return cuzdanRepository.findByAgAdiIgnoreCase(agAdi, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean kullaniciDurumluCuzdaniVarMi(
            Long kullaniciId,
            CuzdanDurumu durum
    ) {
        requireUserOrGlobalAccess(kullaniciId);
        return cuzdanRepository.existsByKullanici_IdAndDurum(
                kullaniciId,
                durum
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Cuzdan> dogrulanmisCuzdanlar(Pageable pageable) {
        requireGlobalReadAccess();
        return cuzdanRepository.findByDurum(
                CuzdanDurumu.DOGRULANDI,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long kullaniciCuzdanSayisi(Long kullaniciId) {
        requireUserOrGlobalAccess(kullaniciId);
        return cuzdanRepository.countByKullanici_Id(kullaniciId);
    }

    @Override
    @Transactional(readOnly = true)
    public long agCuzdanSayisi(String agAdi) {
        requireGlobalReadAccess();
        return cuzdanRepository.countByAgAdiIgnoreCase(agAdi);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cuzdan> adresVeAgIleBul(
            String adres,
            String agAdi
    ) {
        Kullanici girisYapanKullanici = authenticatedUser();
        return cuzdanRepository.adresVeAgIleBul(adres, agAdi)
                .filter(cuzdan -> canReadAllWallets(girisYapanKullanici)
                        || Objects.equals(
                                girisYapanKullanici.getId(),
                                cuzdan.getKullanici().getId()
                        ));
    }

    private Kullanici authenticatedUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof String walletAddress)
                || walletAddress.isBlank()) {
            throw new AccessDeniedException("Kimliği doğrulanmış cüzdan gereklidir.");
        }

        Cuzdan girisCuzdani = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(walletAddress)
                .orElseThrow(() -> new AccessDeniedException(
                        "Giriş yapan cüzdan sistemde bulunamadı."
                ));
        Kullanici kullanici = girisCuzdani.getKullanici();
        if (girisCuzdani.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF
                || kullanici.getRol() == null) {
            throw new AccessDeniedException(
                    "Aktif hesabı olan doğrulanmış bir cüzdan gereklidir."
            );
        }
        return kullanici;
    }

    private void requireGlobalReadAccess() {
        if (!canReadAllWallets(authenticatedUser())) {
            throw new AccessDeniedException(
                    "Tüm cüzdanları görüntüleme yetkiniz bulunmamaktadır."
            );
        }
    }

    private void requireUserOrGlobalAccess(Long kullaniciId) {
        Kullanici girisYapanKullanici = authenticatedUser();
        if (!canReadAllWallets(girisYapanKullanici)
                && !Objects.equals(girisYapanKullanici.getId(), kullaniciId)) {
            throw new AccessDeniedException(
                    "Yalnızca kendi cüzdanlarınızı görüntüleyebilirsiniz."
            );
        }
    }

    private boolean canReadAllWallets(Kullanici kullanici) {
        return kullanici.getRol() == KullaniciRol.SISTEM_YONETICISI
                || kullanici.getRol() == KullaniciRol.DENETCI;
    }

    @Override
    public Cuzdan durumGuncelle(
            Long cuzdanId,
            CuzdanDurumu yeniDurum
    ) {

        Cuzdan cuzdan = cuzdanGetir(cuzdanId);

        cuzdan.setDurum(yeniDurum);

        if (yeniDurum == CuzdanDurumu.DOGRULANDI) {
            cuzdan.setDogrulamaTarihi(LocalDateTime.now());
        } else {
            cuzdan.setDogrulamaTarihi(null);
        }

        return cuzdanRepository.save(cuzdan);
    }

    @Override
    public String nonceOlustur(String cuzdanAdresi) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Cüzdan bulunamadı."
                        )
                );

        if (cuzdan.getDurum() == CuzdanDurumu.IPTAL) {
            throw new IllegalArgumentException(
                    "İptal edilmiş cüzdan doğrulanamaz."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı gereklidir."
            );
        }

        byte[] rastgeleByte = new byte[16];
        secureRandom.nextBytes(rastgeleByte);

        StringBuilder nonce = new StringBuilder();

        for (byte b : rastgeleByte) {
            nonce.append(String.format("%02x", b));
        }

        cuzdan.setNonce(nonce.toString());
        cuzdan.setNonceOlusturmaTarihi(LocalDateTime.now());

        cuzdanRepository.save(cuzdan);

        return nonce.toString();
    }

    @Override
    public String imzaDogrulaVeTokenUret(
            String cuzdanAdresi,
            String imzalananMesaj,
            String imza
    ) {

        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Cüzdan bulunamadı."
                        )
                );

        if (cuzdan.getDurum() == CuzdanDurumu.IPTAL) {
            throw new IllegalArgumentException(
                    "İptal edilmiş cüzdan doğrulanamaz."
            );
        }

        Kullanici kullanici = cuzdan.getKullanici();

        if (kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new IllegalArgumentException(
                    "Aktif kullanıcı hesabı gereklidir."
            );
        }

        if (cuzdan.getNonce() == null ||
                cuzdan.getNonceOlusturmaTarihi() == null) {
            throw new IllegalArgumentException(
                    "Doğrulama için geçerli nonce bulunamadı."
            );
        }

        if (cuzdan.getNonceOlusturmaTarihi()
                .plusMinutes(NONCE_GECERLILIK_DAKIKASI)
                .isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Nonce süresi dolmuş. Yeniden nonce oluşturun."
            );
        }

        if (!cuzdan.getNonce().equals(imzalananMesaj)) {
            throw new IllegalArgumentException(
                    "İmzalanan mesaj kayıtlı nonce ile eşleşmiyor."
            );
        }

        try {
            byte[] imzaBytes = Numeric.hexStringToByteArray(imza);

            if (imzaBytes.length != 65) {
                throw new IllegalArgumentException(
                        "Geçersiz Ethereum imza uzunluğu."
                );
            }

            byte[] mesajBytes =
                    imzalananMesaj.getBytes(StandardCharsets.UTF_8);

            Sign.SignatureData signatureData = new Sign.SignatureData(
                    imzaBytes[64],
                    new byte[]{
                            imzaBytes[0], imzaBytes[1], imzaBytes[2],
                            imzaBytes[3], imzaBytes[4], imzaBytes[5],
                            imzaBytes[6], imzaBytes[7], imzaBytes[8],
                            imzaBytes[9], imzaBytes[10], imzaBytes[11],
                            imzaBytes[12], imzaBytes[13], imzaBytes[14],
                            imzaBytes[15], imzaBytes[16], imzaBytes[17],
                            imzaBytes[18], imzaBytes[19], imzaBytes[20],
                            imzaBytes[21], imzaBytes[22], imzaBytes[23],
                            imzaBytes[24], imzaBytes[25], imzaBytes[26],
                            imzaBytes[27], imzaBytes[28], imzaBytes[29],
                            imzaBytes[30], imzaBytes[31]
                    },
                    new byte[]{
                            imzaBytes[32], imzaBytes[33], imzaBytes[34],
                            imzaBytes[35], imzaBytes[36], imzaBytes[37],
                            imzaBytes[38], imzaBytes[39], imzaBytes[40],
                            imzaBytes[41], imzaBytes[42], imzaBytes[43],
                            imzaBytes[44], imzaBytes[45], imzaBytes[46],
                            imzaBytes[47], imzaBytes[48], imzaBytes[49],
                            imzaBytes[50], imzaBytes[51], imzaBytes[52],
                            imzaBytes[53], imzaBytes[54], imzaBytes[55],
                            imzaBytes[56], imzaBytes[57], imzaBytes[58],
                            imzaBytes[59], imzaBytes[60], imzaBytes[61],
                            imzaBytes[62], imzaBytes[63]
                    }
            );

            BigInteger publicKey = Sign.signedPrefixedMessageToKey(
                    mesajBytes,
                    signatureData
            );

            String kurtarilanAdres = "0x" + Keys.getAddress(publicKey);

            if (!kurtarilanAdres.equalsIgnoreCase(cuzdan.getCuzdanAdresi())) {
                throw new IllegalArgumentException(
                        "MetaMask imzası cüzdan adresiyle eşleşmiyor."
                );
            }

            cuzdan.setDurum(CuzdanDurumu.DOGRULANDI);
            cuzdan.setDogrulamaTarihi(LocalDateTime.now());

            // Nonce tekrar kullanılamaz.
            cuzdan.setNonce(null);
            cuzdan.setNonceOlusturmaTarihi(null);

            cuzdanRepository.save(cuzdan);

            return jwtService.generateToken(
                    cuzdan.getCuzdanAdresi(),
                    kullanici.getRol()
            );

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "MetaMask imzası doğrulanamadı."
            );
        }
    }

    private Cuzdan cuzdanGetir(Long cuzdanId) {
        return cuzdanRepository.findById(cuzdanId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Cüzdan bulunamadı. Cüzdan ID: " + cuzdanId
                        )
                );
    }
}
