
package com.proje.blokzincirbagisplatformu.dto.request;

import com.proje.blokzincirbagisplatformu.model.enums.HarcamaKategorisi;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record HarcamaRequest(

        @NotBlank(message = "Harcama başlığı boş bırakılamaz.")
        @Size(max = 200)
        String baslik,

        @NotBlank(message = "Harcama açıklaması boş bırakılamaz.")
        String aciklama,

        @NotNull(message = "Harcama tutarı zorunludur.")
        @DecimalMin(
                value = "0.01",
                message = "Harcama tutarı sıfırdan büyük olmalıdır."
        )
        BigDecimal tutar,

        @NotBlank(message = "Para birimi boş bırakılamaz.")
        @Size(max = 10)
        String paraBirimi,

        @NotNull(message = "Kampanya seçilmelidir.")
        Long kampanyaId,

        @NotNull(message = "Tedarikçi seçilmelidir.")
        Long tedarikciId,

        HarcamaKategorisi kategori

) {
    public HarcamaRequest(
            String baslik,
            String aciklama,
            BigDecimal tutar,
            String paraBirimi,
            Long kampanyaId,
            Long tedarikciId
    ) {
        this(baslik, aciklama, tutar, paraBirimi, kampanyaId, tedarikciId, HarcamaKategorisi.DIGER);
    }
}
