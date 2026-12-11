package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.KullaniciResponse;
import com.proje.blokzincirbagisplatformu.mapper.KullaniciMapper;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.EpostaDogrulamaKodu;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.DogrulamaTuru;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.EpostaDogrulamaKoduRepository;
import com.proje.blokzincirbagisplatformu.repository.KullaniciRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@Transactional
public class EmailAuthService {

    private static final int KOD_GECERLILIK_DAKIKA = 5;
    private static final Pattern EPOSTA_DESENI = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern GUCLU_SIFRE_DESENI = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final KullaniciRepository kullaniciRepository;
    private final CuzdanRepository cuzdanRepository;
    private final EpostaDogrulamaKoduRepository kodRepository;
    private final PasswordEncoder passwordEncoder;
    private final EpostaGonderimService epostaGonderimService;
    private final JwtService jwtService;
    private final KullaniciMapper kullaniciMapper;

    public EmailAuthService(
            KullaniciRepository kullaniciRepository,
            CuzdanRepository cuzdanRepository,
            EpostaDogrulamaKoduRepository kodRepository,
            PasswordEncoder passwordEncoder,
            EpostaGonderimService epostaGonderimService,
            JwtService jwtService,
            KullaniciMapper kullaniciMapper
    ) {
        this.kullaniciRepository = kullaniciRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kodRepository = kodRepository;
        this.passwordEncoder = passwordEncoder;
        this.epostaGonderimService = epostaGonderimService;
        this.jwtService = jwtService;
        this.kullaniciMapper = kullaniciMapper;
    }

    public Map<String, String> kayitBaslat(String ad, String soyad, String rawEmail, String sifre) {
        if (bosMu(ad) || bosMu(soyad) || bosMu(rawEmail) || bosMu(sifre)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        String email = normalizeEmail(rawEmail);
        if (!EPOSTA_DESENI.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Geçerli bir e-posta adresi giriniz.");
        }

        if (!GUCLU_SIFRE_DESENI.matcher(sifre).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Şifreniz en az 8 karakter, bir büyük harf, bir küçük harf ve bir rakam içermelidir."
            );
        }

        if (kullaniciRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu e-posta adresi zaten kayıtlı.");
        }

        kodRepository.aktifKodlariIptalEt(email, DogrulamaTuru.KAYIT);

        String kod = altiHaneliKodUret();
        EpostaDogrulamaKodu kayit = new EpostaDogrulamaKodu();
        kayit.setEmail(email);
        kayit.setKodHash(passwordEncoder.encode(kod));
        kayit.setTur(DogrulamaTuru.KAYIT);
        kayit.setAd(ad.trim());
        kayit.setSoyad(soyad.trim());
        kayit.setSifreHash(passwordEncoder.encode(sifre));
        kayit.setSonKullanmaTarihi(LocalDateTime.now().plusMinutes(KOD_GECERLILIK_DAKIKA));
        kayit.setKullanildi(false);
        kodRepository.save(kayit);

        epostaGonderimService.dogrulamaKoduGonder(email, kod, false);

        return Map.of("mesaj", "Doğrulama kodu e-posta adresinize gönderildi.");
    }

    public Map<String, String> epostaDogrula(String rawEmail, String kod) {
        if (bosMu(rawEmail) || bosMu(kod)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        String email = normalizeEmail(rawEmail);
        EpostaDogrulamaKodu kayit = kodRepository
                .findTopByEmailIgnoreCaseAndTurAndKullanildiFalseOrderByOlusturmaTarihiDesc(email, DogrulamaTuru.KAYIT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Girdiğiniz kod hatalı."));

        if (kayit.getSonKullanmaTarihi().isBefore(LocalDateTime.now())) {
            kayit.setKullanildi(true);
            kodRepository.save(kayit);
            throw new ResponseStatusException(HttpStatus.GONE, "Kodun süresi doldu. Yeni kod talep ediniz.");
        }

        if (!passwordEncoder.matches(kod.trim(), kayit.getKodHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Girdiğiniz kod hatalı.");
        }

        if (kullaniciRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu e-posta adresi zaten kayıtlı.");
        }

        kayit.setKullanildi(true);
        kodRepository.save(kayit);

        Kullanici kullanici = new Kullanici();
        kullanici.setAd(kayit.getAd());
        kullanici.setSoyad(kayit.getSoyad());
        kullanici.setEmail(email);
        kullanici.setSifreHash(kayit.getSifreHash());
        kullanici.setRol(KullaniciRol.BAGISCI);
        kullanici.setHesapDurumu(HesapDurumu.AKTIF);
        kullanici.setKurum(null);
        kullaniciRepository.save(kullanici);

        return Map.of("mesaj", "Üyeliğiniz başarıyla oluşturuldu.");
    }

    public Map<String, String> kodTekrarGonder(String rawEmail) {
        if (bosMu(rawEmail)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        String email = normalizeEmail(rawEmail);
        if (kullaniciRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bu e-posta adresi zaten kayıtlı.");
        }

        EpostaDogrulamaKodu onceki = kodRepository
                .findTopByEmailIgnoreCaseAndTurOrderByOlusturmaTarihiDesc(email, DogrulamaTuru.KAYIT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bekleyen kayıt başvurusu bulunamadı."));

        kodRepository.aktifKodlariIptalEt(email, DogrulamaTuru.KAYIT);

        String kod = altiHaneliKodUret();
        EpostaDogrulamaKodu yeni = new EpostaDogrulamaKodu();
        yeni.setEmail(email);
        yeni.setKodHash(passwordEncoder.encode(kod));
        yeni.setTur(DogrulamaTuru.KAYIT);
        yeni.setAd(onceki.getAd());
        yeni.setSoyad(onceki.getSoyad());
        yeni.setSifreHash(onceki.getSifreHash());
        yeni.setSonKullanmaTarihi(LocalDateTime.now().plusMinutes(KOD_GECERLILIK_DAKIKA));
        yeni.setKullanildi(false);
        kodRepository.save(yeni);

        epostaGonderimService.dogrulamaKoduGonder(email, kod, false);

        return Map.of("mesaj", "Yeni doğrulama kodu e-posta adresinize gönderildi.");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> girisYap(String rawEmail, String sifre) {
        if (bosMu(rawEmail) || bosMu(sifre)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        String email = normalizeEmail(rawEmail);
        if (!EPOSTA_DESENI.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Geçerli bir e-posta adresi giriniz.");
        }

        Kullanici kullanici = kullaniciRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-posta adresi veya şifre hatalı."));

        if (kullanici.getSifreHash() == null || !passwordEncoder.matches(sifre, kullanici.getSifreHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-posta adresi veya şifre hatalı.");
        }

        if (kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hesabınız aktif değil.");
        }

        if (kullanici.getRol() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Kullanıcı rolü tanımlanmamış.");
        }

        List<Cuzdan> dogrulanmisCuzdanlar = cuzdanRepository
                .findByKullanici_IdAndDurum(kullanici.getId(), CuzdanDurumu.DOGRULANDI);

        String jwtSubject = dogrulanmisCuzdanlar.isEmpty()
                ? kullanici.getEmail()
                : dogrulanmisCuzdanlar.get(0).getCuzdanAdresi();

        String token = jwtService.generateToken(jwtSubject, kullanici.getRol());
        KullaniciResponse kullaniciResponse = kullaniciMapper.entityToResponse(kullanici);

        return Map.of(
                "token", token,
                "kullanici", kullaniciResponse,
                "mesaj", "Giriş işleminiz başarılı."
        );
    }

    public Map<String, String> sifremiUnuttum(String rawEmail) {
        if (bosMu(rawEmail)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        String email = normalizeEmail(rawEmail);
        if (!EPOSTA_DESENI.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Geçerli bir e-posta adresi giriniz.");
        }

        Kullanici kullanici = kullaniciRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Bu e-posta adresiyle kayıtlı aktif bir hesap bulunamadı."));

        if (kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hesabınız aktif değil.");
        }

        kodRepository.aktifKodlariIptalEt(email, DogrulamaTuru.SIFRE_SIFIRLAMA);

        String kod = altiHaneliKodUret();
        EpostaDogrulamaKodu kayit = new EpostaDogrulamaKodu();
        kayit.setEmail(email);
        kayit.setKodHash(passwordEncoder.encode(kod));
        kayit.setTur(DogrulamaTuru.SIFRE_SIFIRLAMA);
        kayit.setSonKullanmaTarihi(LocalDateTime.now().plusMinutes(KOD_GECERLILIK_DAKIKA));
        kayit.setKullanildi(false);
        kodRepository.save(kayit);

        epostaGonderimService.dogrulamaKoduGonder(email, kod, true);

        return Map.of("mesaj", "Şifre sıfırlama kodu e-posta adresinize gönderildi.");
    }

    public Map<String, String> sifreSifirla(String rawEmail, String kod, String yeniSifre) {
        if (bosMu(rawEmail) || bosMu(kod) || bosMu(yeniSifre)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lütfen tüm zorunlu alanları doldurunuz.");
        }

        if (!GUCLU_SIFRE_DESENI.matcher(yeniSifre).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Şifreniz en az 8 karakter, bir büyük harf, bir küçük harf ve bir rakam içermelidir."
            );
        }

        String email = normalizeEmail(rawEmail);
        EpostaDogrulamaKodu kayit = kodRepository
                .findTopByEmailIgnoreCaseAndTurAndKullanildiFalseOrderByOlusturmaTarihiDesc(email, DogrulamaTuru.SIFRE_SIFIRLAMA)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Girdiğiniz kod hatalı."));

        if (kayit.getSonKullanmaTarihi().isBefore(LocalDateTime.now())) {
            kayit.setKullanildi(true);
            kodRepository.save(kayit);
            throw new ResponseStatusException(HttpStatus.GONE, "Kodun süresi doldu. Yeni kod talep ediniz.");
        }

        if (!passwordEncoder.matches(kod.trim(), kayit.getKodHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Girdiğiniz kod hatalı.");
        }

        Kullanici kullanici = kullaniciRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kullanıcı bulunamadı."));

        kayit.setKullanildi(true);
        kodRepository.save(kayit);

        kullanici.setSifreHash(passwordEncoder.encode(yeniSifre));
        kullaniciRepository.save(kullanici);

        return Map.of("mesaj", "Şifreniz başarıyla güncellendi.");
    }

    private String altiHaneliKodUret() {
        int sayi = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", sayi);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean bosMu(String deger) {
        return deger == null || deger.isBlank();
    }
}
