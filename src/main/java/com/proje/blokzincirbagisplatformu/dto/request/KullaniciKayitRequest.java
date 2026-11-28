
package com.proje.blokzincirbagisplatformu.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record KullaniciKayitRequest(

        @NotBlank(message = "Ad alanı boş bırakılamaz.")
        @Size(max = 50, message = "Ad en fazla 50 karakter olabilir.")
        String ad,

        @NotBlank(message = "Soyad alanı boş bırakılamaz.")
        @Size(max = 50, message = "Soyad en fazla 50 karakter olabilir.")
        String soyad,

        @NotBlank(message = "E-posta alanı boş bırakılamaz.")
        @Email(message = "Geçerli bir e-posta adresi giriniz.")
        @Size(max = 100)
        String email,

        @Pattern(regexp = "^[0-9+()\\- ]{10,30}$",
                message = "Geçerli bir telefon numarası giriniz.")
        String telefon,

        @NotBlank(message = "Cüzdan adresi boş bırakılamaz.")
        @Pattern(
                regexp = "^0x[0-9a-fA-F]{40}$",
                message = "Geçerli bir Ethereum cüzdan adresi giriniz."
        )
        String cuzdanAdresi,

        @NotBlank(message = "Ağ adı boş bırakılamaz.")
        @Size(max = 100)
        String agAdi

) {
}
