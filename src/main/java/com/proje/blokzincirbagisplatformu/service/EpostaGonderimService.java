package com.proje.blokzincirbagisplatformu.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class EpostaGonderimService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public EpostaGonderimService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public void dogrulamaKoduGonder(String aliciEmail, String kod, boolean sifreSifirlama) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender == null
                || mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            log.warn("SMTP yapılandırması (MAIL_USERNAME/MAIL_PASSWORD) eksik. Doğrulama kodu gönderilemedi. Alıcı: {}", aliciEmail);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "E-posta gönderim servisi (SMTP) yapılandırılmamış. Lütfen .env dosyasına MAIL_USERNAME ve MAIL_PASSWORD ekleyiniz."
            );
        }

        SimpleMailMessage mesaj = new SimpleMailMessage();
        mesaj.setFrom(mailUsername);
        mesaj.setTo(aliciEmail);
        mesaj.setSubject(
                sifreSifirlama
                        ? "DeğerZinciri - Şifre Sıfırlama Doğrulama Kodu"
                        : "DeğerZinciri - E-posta Doğrulama Kodu"
        );
        mesaj.setText(
                (sifreSifirlama
                        ? "Şifrenizi sıfırlamak için doğrulama kodunuz: "
                        : "Üyeliğinizi tamamlamak için doğrulama kodunuz: ")
                        + kod
                        + "\n\nBu kod 5 dakika boyunca geçerlidir ve tek kullanımlıktır."
        );

        try {
            mailSender.send(mesaj);
        } catch (MailException ex) {
            log.error("SMTP e-posta gönderimi başarısız oldu. Alıcı: {}", aliciEmail, ex);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Doğrulama e-postası gönderilemedi. Lütfen SMTP ayarlarınızı kontrol ediniz."
            );
        }
    }
}
