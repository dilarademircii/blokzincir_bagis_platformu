package com.proje.blokzincirbagisplatformu.controller;

import com.proje.blokzincirbagisplatformu.service.EmailAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class EmailAuthController {

    private final EmailAuthService emailAuthService;

    public EmailAuthController(EmailAuthService emailAuthService) {
        this.emailAuthService = emailAuthService;
    }

    public record KayitRequest(String ad, String soyad, String email, String sifre) {}

    public record EpostaDogrulaRequest(String email, String kod) {}

    public record EpostaRequest(String email) {}

    public record GirisRequest(String email, String sifre) {}

    public record SifreSifirlaRequest(String email, String kod, String yeniSifre) {}

    @PostMapping("/kayit")
    public ResponseEntity<Map<String, String>> kayit(@RequestBody KayitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(emailAuthService.kayitBaslat(
                        request.ad(),
                        request.soyad(),
                        request.email(),
                        request.sifre()
                ));
    }

    @PostMapping("/eposta-dogrula")
    public ResponseEntity<Map<String, String>> epostaDogrula(@RequestBody EpostaDogrulaRequest request) {
        return ResponseEntity.ok(
                emailAuthService.epostaDogrula(request.email(), request.kod())
        );
    }

    @PostMapping("/kod-tekrar-gonder")
    public ResponseEntity<Map<String, String>> kodTekrarGonder(@RequestBody EpostaRequest request) {
        return ResponseEntity.ok(
                emailAuthService.kodTekrarGonder(request.email())
        );
    }

    @PostMapping("/giris")
    public ResponseEntity<Map<String, Object>> giris(@RequestBody GirisRequest request) {
        return ResponseEntity.ok(
                emailAuthService.girisYap(request.email(), request.sifre())
        );
    }

    @PostMapping("/sifremi-unuttum")
    public ResponseEntity<Map<String, String>> sifremiUnuttum(@RequestBody EpostaRequest request) {
        return ResponseEntity.ok(
                emailAuthService.sifremiUnuttum(request.email())
        );
    }

    @PostMapping("/sifre-sifirla")
    public ResponseEntity<Map<String, String>> sifreSifirla(@RequestBody SifreSifirlaRequest request) {
        return ResponseEntity.ok(
                emailAuthService.sifreSifirla(request.email(), request.kod(), request.yeniSifre())
        );
    }
}
