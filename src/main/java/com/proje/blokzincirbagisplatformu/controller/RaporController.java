package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import com.proje.blokzincirbagisplatformu.dto.response.RaporOzetResponse;
import com.proje.blokzincirbagisplatformu.service.DenetimSorguService;
import com.proje.blokzincirbagisplatformu.service.RaporService;
import com.proje.blokzincirbagisplatformu.service.RaporSorguService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/raporlar")
public class RaporController {

    private final RaporSorguService raporSorguService;
    private final DenetimSorguService denetimSorguService;
    private final RaporService raporService;

    public RaporController(
            RaporSorguService raporSorguService,
            DenetimSorguService denetimSorguService,
            RaporService raporService) {
        this.raporSorguService = raporSorguService;
        this.denetimSorguService = denetimSorguService;
        this.raporService = raporService;
    }

    @GetMapping("/ozet")
    @PreAuthorize("hasAnyRole('BAGISCI', 'KURUM_YONETICISI', 'SISTEM_YONETICISI')")
    public ResponseEntity<RaporOzetResponse> ozetGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(required = false) Long kampanyaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis) {
        return ResponseEntity.ok(raporSorguService.ozetGetir(
                cuzdanAdresi, kampanyaId, baslangic, bitis));
    }

    @GetMapping(value = "/ozet.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('BAGISCI', 'KURUM_YONETICISI', 'SISTEM_YONETICISI')")
    public ResponseEntity<ByteArrayResource> ozetPdfGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(required = false) Long kampanyaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis) {
        RaporOzetResponse report = raporSorguService.ozetGetir(
                cuzdanAdresi, kampanyaId, baslangic, bitis);
        return pdfResponse(raporService.ozetRaporuPdfOlustur(report),
                "sistem-raporu.pdf");
    }

    @GetMapping(value = "/denetim.pdf",
            produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('DENETCI', 'SISTEM_YONETICISI')")
    public ResponseEntity<StreamingResponseBody> denetimPdfGetir(
            @AuthenticationPrincipal String cuzdanAdresi,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime baslangic,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime bitis) {
        String range = baslangic + " - " + bitis;
        StreamingResponseBody body = output -> raporService
                .denetimRaporuPdfAkisiOlustur(
                        pageable -> denetimSorguService.filtrele(
                                cuzdanAdresi, baslangic, bitis, null,
                                null, null, null, pageable),
                        range,
                        output);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"denetim-raporu.pdf\"")
                .body(body);
    }

    private ResponseEntity<ByteArrayResource> pdfResponse(
            byte[] content, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(new ByteArrayResource(content));
    }
}
