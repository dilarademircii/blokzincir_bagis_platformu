package com.proje.blokzincirbagisplatformu.service;

import com.proje.blokzincirbagisplatformu.dto.response.DenetimKaydiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaporServiceTest {

    @Test
    void auditPdfLoadsAllRecordsUsingBoundedPages() {
        RaporService service = new RaporService();
        AtomicInteger loadedRecords = new AtomicInteger();
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.denetimRaporuPdfAkisiOlustur(pageable -> {
            List<DenetimKaydiResponse> records = recordsFor(pageable);
            loadedRecords.addAndGet(records.size());
            return new PageImpl<>(records, pageable, 501);
        }, "test-period", output);

        assertEquals(501, loadedRecords.get());
        assertTrue(output.toByteArray().length > 0);
    }

    private List<DenetimKaydiResponse> recordsFor(Pageable pageable) {
        int first = Math.toIntExact(pageable.getOffset());
        int count = Math.min(250, 501 - first);
        List<DenetimKaydiResponse> records = new ArrayList<>(count);
        for (int i = first; i < first + count; i++) {
            records.add(new DenetimKaydiResponse(
                    (long) i + 1,
                    1L,
                    "TEST",
                    "Bagis",
                    1L,
                    LocalDateTime.of(2025, 1, 1, 0, 0)
            ));
        }
        return records;
    }
}
