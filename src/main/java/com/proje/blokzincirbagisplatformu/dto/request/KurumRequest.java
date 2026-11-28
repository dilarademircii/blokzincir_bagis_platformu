package com.proje.blokzincirbagisplatformu.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KurumRequest(

        @NotBlank(message = "Kurum adı boş bırakılamaz.")
        @Size(max = 150)
        String kurumAdi,

        @NotBlank(message = "Vergi numarası boş bırakılamaz.")
        @Size(max = 20)
        String vergiNumarasi,

        @Size(max = 500)
        String adres,

        @Size(max = 20)
        String telefon,

        @Email(message = "Geçerli bir e-posta adresi giriniz.")
        @Size(max = 100)
        String email,

        @Size(max = 500)
        String aciklama

) {}