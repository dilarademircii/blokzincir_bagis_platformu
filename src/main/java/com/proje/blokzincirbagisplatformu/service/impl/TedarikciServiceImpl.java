package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.model.Tedarikci;
import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.TedarikciRepository;
import com.proje.blokzincirbagisplatformu.service.TedarikciService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class TedarikciServiceImpl extends TemelServiceImpl<Tedarikci>
        implements TedarikciService {

    private final TedarikciRepository tedarikciRepository;
    private final CuzdanRepository cuzdanRepository;

    public TedarikciServiceImpl(
            TedarikciRepository tedarikciRepository,
            CuzdanRepository cuzdanRepository) {
        super(tedarikciRepository);
        this.tedarikciRepository = tedarikciRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Tedarikci> tumunuGetir() {
        Kullanici operator = readAccessUser();
        if (globalRead(operator)) {
            return tedarikciRepository.findAll();
        }
        return tedarikciRepository.findByKurum_IdOrKurumIsNull(
                operator.getKurum().getId());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Tedarikci> idIleGetir(Long id) {
        Kullanici operator = readAccessUser();
        Optional<Tedarikci> supplier = tedarikciRepository.findById(id);
        if (supplier.isEmpty() || globalRead(operator)) {
            return supplier;
        }
        Long ownerInstitutionId = supplier.get().getKurum() == null
                ? null : supplier.get().getKurum().getId();
        return ownerInstitutionId == null
                || ownerInstitutionId.equals(operator.getKurum().getId())
                ? supplier : Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Tedarikci> vergiNumarasiIleGetir(String vergiNumarasi) {
        return tedarikciRepository.findByVergiNumarasi(vergiNumarasi);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean vergiNumarasiKayitliMi(String vergiNumarasi) {
        return tedarikciRepository.existsByVergiNumarasi(vergiNumarasi);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean emailKayitliMi(String email) {
        return tedarikciRepository.existsByEmailIgnoreCase(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Tedarikci> emailIleGetir(String email) {
        return tedarikciRepository.findByEmailIgnoreCase(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tedarikci> aktifTedarikciler(Pageable pageable) {
        return tedarikciRepository.findByAktifTrue(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tedarikci> pasifTedarikciler(Pageable pageable) {
        return tedarikciRepository.findByAktifFalse(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tedarikci> firmaAdiIleAra(String firmaAdi, Pageable pageable) {
        return tedarikciRepository.findByFirmaAdiContainingIgnoreCase(firmaAdi, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tedarikci> harcamasiBulunanlar(Pageable pageable) {
        return tedarikciRepository.harcamasiBulunanTedarikcileriGetir(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long harcamaSayisi(Long tedarikciId) {
        return tedarikciRepository.harcamaSayisiniGetir(tedarikciId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Tedarikci> ara(String arama, Pageable pageable) {
        return tedarikciRepository.tedarikciAra(arama, pageable);
    }
    @Override
    public Tedarikci kaydet(Tedarikci tedarikci) {
        Kullanici operator = authenticatedUser();
        if (operator.getRol() == KullaniciRol.KURUM_YONETICISI) {
            if (operator.getKurum() == null) {
                throw new AccessDeniedException(
                        "Kullanıcının bağlı olduğu kurum bulunamadı.");
            }
            if (tedarikci.getId() == null) {
                tedarikci.setKurum(operator.getKurum());
            } else {
                Tedarikci existing = tedarikciRepository
                        .findById(tedarikci.getId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Tedarikçi bulunamadı."));
                if (existing.getKurum() == null
                        || !operator.getKurum().getId().equals(
                        existing.getKurum().getId())) {
                    throw new AccessDeniedException(
                            "Yalnızca kendi kurumunuzun tedarikçilerini "
                                    + "değiştirebilirsiniz.");
                }
                tedarikci.setKurum(existing.getKurum());
            }
        } else if (operator.getRol() != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Tedarikçi oluşturma veya güncelleme yetkiniz yok.");
        }

        String cuzdanAdresi = tedarikci.getCuzdanAdresi();

        // Cüzdan adresi girilmişse benzersizlik kontrolü yap
        if (cuzdanAdresi != null && !cuzdanAdresi.isBlank()) {

            boolean adresKayitli;

            if (tedarikci.getId() == null) {
                // Yeni tedarikçi ekleniyorsa
                adresKayitli =
                        tedarikciRepository.existsByCuzdanAdresi(cuzdanAdresi);

            } else {
                // Güncelleme yapılıyorsa kendi kaydını hariç tut
                adresKayitli =
                        tedarikciRepository.existsByCuzdanAdresiAndIdNot(
                                cuzdanAdresi,
                                tedarikci.getId()
                        );
            }

            if (adresKayitli) {
                throw new IllegalArgumentException(
                        "Bu Ethereum cüzdan adresi başka bir tedarikçiye kayıtlı."
                );
            }
        }

        return super.kaydet(tedarikci);
    }
    @Override
    public Tedarikci durumGuncelle(Long tedarikciId, Boolean aktif) {
        if (authenticatedUser().getRol()
                != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Yalnızca sistem yöneticisi tedarikçiyi "
                            + "etkinleştirip devre dışı bırakabilir.");
        }
        Tedarikci tedarikci = tedarikciRepository.findById(tedarikciId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Tedarikçi bulunamadı."));

        tedarikci.setAktif(aktif); // Eğer entity'de setAktif metodu yoksa alan ismine göre güncelleyebilirsin
        return tedarikciRepository.save(tedarikci);
    }

    @Override
    public void sil(Long id) {
        if (authenticatedUser().getRol()
                != KullaniciRol.SISTEM_YONETICISI) {
            throw new AccessDeniedException(
                    "Tedarikçi silme yetkisi yalnızca sistem yöneticisindedir.");
        }
        super.sil(id);
    }

    private Kullanici readAccessUser() {
        Kullanici user = authenticatedUser();
        if (!globalRead(user)
                && (user.getRol() != KullaniciRol.KURUM_YONETICISI
                || user.getKurum() == null)) {
            throw new AccessDeniedException(
                    "Tedarikçileri görüntüleme yetkiniz bulunmamaktadır.");
        }
        return user;
    }

    private boolean globalRead(Kullanici user) {
        return user.getRol() == KullaniciRol.SISTEM_YONETICISI
                || user.getRol() == KullaniciRol.DENETCI;
    }

    private Kullanici authenticatedUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof String address)
                || address.isBlank()) {
            throw new AccessDeniedException(
                    "Kimliği doğrulanmış cüzdan gereklidir.");
        }
        Cuzdan wallet = cuzdanRepository
                .findByCuzdanAdresiIgnoreCase(address)
                .orElseThrow(() -> new AccessDeniedException(
                        "Cüzdan doğrulanamadı."));
        Kullanici user = wallet.getKullanici();
        if (wallet.getDurum() != CuzdanDurumu.DOGRULANDI
                || user == null
                || user.getHesapDurumu() != HesapDurumu.AKTIF
                || user.getRol() == null) {
            throw new AccessDeniedException(
                    "Aktif ve doğrulanmış kullanıcı hesabı gereklidir.");
        }
        return user;
    }
}