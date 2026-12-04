package com.proje.blokzincirbagisplatformu.service;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import com.proje.blokzincirbagisplatformu.dto.response.RaporOzetResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

@Service
public class RaporService {

    /**
     * Belirli bir bağış veya işlem için txHash içeren PDF dekontu üretir.
     */
    public byte[] bagisDekontuOlustur(
            String donorName, String campaignTitle,
            BigDecimal amount, String txHash) {
        Document document = new Document();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            document.add(new Paragraph("BLOKZİNCİR TABANLI BAĞIŞ TAKİP PLATFORMU"));
            document.add(new Paragraph("------------------------------------------------------------------------"));
            document.add(new Paragraph("DEKONT / İŞLEM ONAY BELGESİ"));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Bağışçı: " + donorName));
            document.add(new Paragraph("Kampanya: " + campaignTitle));
            document.add(new Paragraph("Bağış Tutarı: " + amount + " ETH / Test Token"));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Blokzincir İşlem Özeti (TxHash):"));
            document.add(new Paragraph(txHash));
            document.add(new Paragraph("Doğrulama Bağlantısı: https://sepolia.etherscan.io/tx/" + txHash));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Bu belge sistem tarafından otomatik olarak üretilmiştir."));

            document.close();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "PDF dekontu oluşturulurken hata meydana geldi.", e);
        }

        return out.toByteArray();
    }

    public byte[] ozetRaporuPdfOlustur(RaporOzetResponse rapor) {
        Document document = new Document();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph("BLOKZİNCİR BAĞIŞ PLATFORMU"));
            document.add(new Paragraph("Sistem raporu"));
            document.add(new Paragraph(
                    "Dönem: " + rapor.baslangic() + " - " + rapor.bitis()));
            document.add(new Paragraph("Bağışlar"));
            rapor.bagislar().forEach(row -> {
                document.add(new Paragraph(
                        row.paraBirimi()
                                + ": başarılı toplam " + row.basariliToplam()
                                + ", başarılı " + row.basariliSayisi()
                                + ", başarısız " + row.basarisizSayisi()
                                + ", bekleyen " + row.bekleyenSayisi()));
            });
            document.add(new Paragraph("Harcamalar"));
            rapor.harcamalar().forEach(row -> {
                document.add(new Paragraph(
                        row.paraBirimi()
                                + ": gerçekleşen " + row.gerceklesenToplam()
                                + ", onaylanan " + row.onaylananToplam()
                                + ", reddedilen " + row.reddedilenToplam()));
            });
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Sistem raporu PDF olarak oluşturulamadı.", e);
        }
    }

    public byte[] denetimRaporuPdfOlustur(
            List<DenetimKaydiResponse> kayitlar,
            String aralik) {
        Document document = new Document();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph("BLOKZİNCİR BAĞIŞ PLATFORMU"));
            document.add(new Paragraph("Denetim raporu"));
            document.add(new Paragraph("Dönem: " + aralik));
            for (DenetimKaydiResponse kayit : kayitlar) {
                document.add(new Paragraph(
                        "#" + kayit.id()
                                + " | " + kayit.islemTuru()
                                + " | " + kayit.varlikTuru()
                                + " | " + kayit.varlikId()
                                + " | " + kayit.islemTarihi()));
            }
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Denetim raporu PDF olarak oluşturulamadı.", e);
        }
    }

    public void denetimRaporuPdfAkisiOlustur(
            Function<Pageable, Page<DenetimKaydiResponse>> pageLoader,
            String aralik,
            OutputStream output) {
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, output);
            document.open();
            document.add(new Paragraph("BLOKZİNCİR BAĞIŞ PLATFORMU"));
            document.add(new Paragraph("Denetim raporu"));
            document.add(new Paragraph("Dönem: " + aralik));

            int pageNumber = 0;
            Page<DenetimKaydiResponse> page;
            do {
                Pageable pageable = PageRequest.of(
                        pageNumber++,
                        250,
                        Sort.by(Sort.Direction.ASC, "id"));
                page = pageLoader.apply(pageable);
                for (DenetimKaydiResponse record : page.getContent()) {
                    document.add(new Paragraph(
                            "#" + record.id()
                                    + " | " + record.islemTuru()
                                    + " | " + record.varlikTuru()
                                    + " | " + record.varlikId()
                                    + " | " + record.islemTarihi()));
                }
            } while (page.hasNext());

            document.close();
        } catch (Exception e) {
            if (document.isOpen()) {
                document.close();
            }
            throw new IllegalStateException(
                    "Denetim raporu PDF olarak oluşturulamadı.", e);
        }
    }
}