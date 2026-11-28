package com.proje.blokzincirbagisplatformu.service.impl;

import com.proje.blokzincirbagisplatformu.exception.EntityNotFoundException;
import com.proje.blokzincirbagisplatformu.model.Cuzdan;
import com.proje.blokzincirbagisplatformu.model.BlockchainIslem;
import com.proje.blokzincirbagisplatformu.model.Kullanici;
import com.proje.blokzincirbagisplatformu.model.enums.CuzdanDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.HesapDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.KullaniciRol;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemDurumu;
import com.proje.blokzincirbagisplatformu.model.enums.BlockchainIslemTuru;
import com.proje.blokzincirbagisplatformu.repository.CuzdanRepository;
import com.proje.blokzincirbagisplatformu.repository.BlockchainIslemRepository;
import com.proje.blokzincirbagisplatformu.service.BlockchainIslemService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class BlockchainIslemServiceImpl extends TemelServiceImpl<BlockchainIslem>
        implements BlockchainIslemService {

    private final BlockchainIslemRepository blockchainIslemRepository;
    private final CuzdanRepository cuzdanRepository;

    public BlockchainIslemServiceImpl(
            BlockchainIslemRepository blockchainIslemRepository,
            CuzdanRepository cuzdanRepository) {
        super(blockchainIslemRepository);
        this.blockchainIslemRepository = blockchainIslemRepository;
        this.cuzdanRepository = cuzdanRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean transactionHashKayitliMi(String transactionHash) {
        return blockchainIslemRepository.existsByTransactionHash(transactionHash);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BlockchainIslem> transactionHashIleGetir(String transactionHash) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByTransactionHash(transactionHash);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> chainIdIleGetir(Long chainId, Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByChainId(chainId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> durumIleGetir(BlockchainIslemDurumu durum, Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByDurum(durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> islemTuruIleGetir(BlockchainIslemTuru islemTuru, Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByIslemTuru(islemTuru, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> chainIdVeDurumIleGetir(Long chainId, BlockchainIslemDurumu durum, Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByChainIdAndDurum(chainId, durum, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockchainIslem> bagisIdIleGetir(Long bagisId) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByBagis_Id(bagisId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockchainIslem> harcamaIdIleGetir(Long harcamaId) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByHarcama_Id(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> onaylanmisIslemler(Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByOnaylanmaTarihiIsNotNull(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> onaylanmamisIslemler(Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByOnaylanmaTarihiIsNull(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BlockchainIslem> tarihAraligiIleGetir(LocalDateTime baslangic, LocalDateTime bitis, Pageable pageable) {
        requireAuditReadAccess();
        return blockchainIslemRepository.findByOlusturmaTarihiBetween(baslangic, bitis, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockchainIslem> bekleyenIslemleriGetir(Long chainId, BlockchainIslemDurumu durum) {
        requireAuditReadAccess();
        return blockchainIslemRepository.bekleyenIslemleriGetir(chainId, durum);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean bagisTuruIleVarMi(Long bagisId, BlockchainIslemTuru islemTuru) {
        return blockchainIslemRepository.existsByBagis_IdAndIslemTuru(bagisId, islemTuru);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean harcamaIslemiVarMi(Long harcamaId) {
        return blockchainIslemRepository.existsByHarcama_Id(harcamaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BlockchainIslem> detayliGetir(Long islemId) {
        requireAuditReadAccess();
        return blockchainIslemRepository.islemDetayiniGetir(islemId);
    }

    @Override
    @Transactional(readOnly = true)
    public long chainIdVeDurumSayisi(Long chainId, BlockchainIslemDurumu durum) {
        requireAuditReadAccess();
        return blockchainIslemRepository.countByChainIdAndDurum(chainId, durum);
    }

    // -------------------------------------------------------------------------
    @SuppressWarnings("unused")
    private BlockchainIslem islemGetir(Long islemId) {
        return blockchainIslemRepository.findById(islemId)
                .orElseThrow(() -> new EntityNotFoundException("Blockchain İşlemi", islemId));
    }

    private void requireAuditReadAccess() {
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
                || (user.getRol() != KullaniciRol.SISTEM_YONETICISI
                && user.getRol() != KullaniciRol.DENETCI)) {
            throw new AccessDeniedException(
                    "Blockchain işlem kayıtlarını görüntüleme "
                            + "yetkiniz bulunmamaktadır.");
        }
    }

}
