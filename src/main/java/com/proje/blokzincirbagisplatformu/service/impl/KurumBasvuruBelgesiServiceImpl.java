package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.dto.response.KurumBasvuruBelgesiResponse;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.KurumBasvuruBelgesi;
import com.proje.blokzincirbagisplatformu.model.KurumBasvurusu;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.KurumBasvuruDurumu;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvuruBelgesiRepository;
import com.proje.blokzincirbagisplatformu.repository.KurumBasvurusuRepository;
import com.proje.blokzincirbagisplatformu.repository.KanitBelgesiRepository;
import com.proje.blokzincirbagisplatformu.service.KanitBelgesiDosyaService;
import com.proje.blokzincirbagisplatformu.service.KurumBasvuruBelgesiService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@Transactional
public class KurumBasvuruBelgesiServiceImpl
        implements KurumBasvuruBelgesiService {

    private final KurumBasvuruBelgesiRepository belgeRepository;
    private final KurumBasvurusuRepository basvuruRepository;
    private final CuzdanRepository cuzdanRepository;
    private final KanitBelgesiRepository kanitBelgesiRepository;
    private final KanitBelgesiDosyaService dosyaService;

    public KurumBasvuruBelgesiServiceImpl(
            KurumBasvuruBelgesiRepository belgeRepository,
            KurumBasvurusuRepository basvuruRepository,
            CuzdanRepository cuzdanRepository,
            KanitBelgesiRepository kanitBelgesiRepository,
            KanitBelgesiDosyaService dosyaService) {
        this.belgeRepository = belgeRepository;
        this.basvuruRepository = basvuruRepository;
        this.cuzdanRepository = cuzdanRepository;
        this.kanitBelgesiRepository = kanitBelgesiRepository;
        this.dosyaService = dosyaService;
    }

    @Override
    public KurumBasvuruBelgesiResponse belgeYukle(
            Long basvuruId, MultipartFile dosya, String cuzdanAdresi) {
        Kullanici kullanici = aktifKullaniciGetir(cuzdanAdresi);
        KurumBasvurusu basvuru = basvuruRepository.findById(basvuruId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum başvurusu bulunamadı."));
        if (!basvuru.getBasvuran().getId().equals(kullanici.getId())
                || basvuru.getDurum() != KurumBasvuruDurumu.BEKLEMEDE) {
            throw new AccessDeniedException(
                    "Yalnızca kendi bekleyen başvurunuza belge yükleyebilirsiniz.");
        }

        KanitBelgesiDosyaService.KaydedilenDosya saved =
                dosyaService.dosyaKaydet(dosya);
        try {
            if (belgeRepository.existsByDosyaHash(saved.dosyaHash())
                    || kanitBelgesiRepository.existsByDosyaHash(
                    saved.dosyaHash())) {
                throw new IllegalArgumentException(
                        "Bu dosya daha önce sisteme yüklenmiş.");
            }
            KurumBasvuruBelgesi belge = new KurumBasvuruBelgesi();
            belge.setBasvuru(basvuru);
            belge.setYukleyen(kullanici);
            belge.setDosyaAdi(saved.dosyaAdi());
            belge.setDosyaYolu(saved.dosyaYolu());
            belge.setDosyaHash(saved.dosyaHash());
            return response(belgeRepository.saveAndFlush(belge));
        } catch (RuntimeException e) {
            try {
                dosyaService.dosyaSil(saved.dosyaYolu());
            } catch (RuntimeException deleteFailure) {
                e.addSuppressed(deleteFailure);
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<KurumBasvuruBelgesiResponse> basvuruBelgeleriniGetir(
            Long basvuruId, String cuzdanAdresi) {
        KurumBasvurusu basvuru = basvuruRepository.findById(basvuruId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum başvurusu bulunamadı."));
        erisimDogrula(basvuru.getBasvuran(), cuzdanAdresi);
        return belgeRepository
                .findByBasvuru_IdOrderByYuklenmeTarihiAsc(basvuruId)
                .stream().map(this::response).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<ByteArrayResource> belgeIndir(
            Long belgeId, String cuzdanAdresi) {
        KurumBasvuruBelgesi belge = belgeRepository.findWithOwnerById(belgeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Kurum başvuru belgesi bulunamadı."));
        erisimDogrula(belge.getBasvuru().getBasvuran(), cuzdanAdresi);
        byte[] content = dosyaService.dosyaOku(belge.getDosyaYolu());
        MediaType mediaType = MediaType.parseMediaType(
                dosyaService.mimeTypeGetir(belge.getDosyaAdi()));
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(belge.getDosyaAdi(),
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .body(new ByteArrayResource(content));
    }

    private Kullanici aktifKullaniciGetir(String cuzdanAdresi) {
        if (cuzdanAdresi == null || cuzdanAdresi.isBlank()) {
            throw new AccessDeniedException("Giriş yapan cüzdan bulunamadı.");
        }
        Cuzdan cuzdan = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(cuzdanAdresi)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici kullanici = cuzdan.getKullanici();
        if (cuzdan.getDurum() != CuzdanDurumu.DOGRULANDI
                || kullanici == null
                || kullanici.getHesapDurumu() != HesapDurumu.AKTIF) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return kullanici;
    }

    private void erisimDogrula(
            Kullanici basvuran, String cuzdanAdresi) {
        Kullanici kullanici = aktifKullaniciGetir(cuzdanAdresi);
        if (kullanici.getRol() != KullaniciRol.SISTEM_YONETICISI
                && !basvuran.getId().equals(kullanici.getId())) {
            throw new AccessDeniedException(
                    "Bu kurum başvurusuna erişim yetkiniz bulunmamaktadır.");
        }
    }

    private KurumBasvuruBelgesiResponse response(
            KurumBasvuruBelgesi belge) {
        return new KurumBasvuruBelgesiResponse(
                belge.getId(),
                belge.getBasvuru().getId(),
                belge.getDosyaAdi(),
                belge.getDosyaHash(),
                belge.getYukleyen().getId(),
                belge.getYuklenmeTarihi());
    }
}
