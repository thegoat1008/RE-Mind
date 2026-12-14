package com.remind.auth;

import java.security.SecureRandom;
import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Signup/login beans. On only where auth.enabled=true (the local community profiles), so the shared
 * dev/prod databases are never altered. The sending mail account is set on the local page
 * /mail-settings.html; AUTH_MAIL_* (e.g. in .env.community) is the fallback.
 */
@Configuration
@ConditionalOnProperty(name = "auth.enabled", havingValue = "true")
public class AuthConfiguration {
    @Bean MailSettingsService authMailSettings(DataSource dataSource,
            @Value("${auth.mail.host:smtp.gmail.com}") String host,
            @Value("${auth.mail.port:587}") int port,
            @Value("${auth.mail.username:}") String username,
            @Value("${auth.mail.password:}") String password,
            @Value("${auth.mail.from:}") String from) {
        MailSettingsService service = new MailSettingsService(JdbcClient.create(dataSource),
            new MailSettingsService.Settings(host, port, username, password, from),
            JavaMailSenderImpl::testConnection, Clock.systemUTC());
        service.initialize();
        return service;
    }

    @Bean AuthService authService(DataSource dataSource, VerificationMailer mailer) {
        AuthService service = new AuthService(JdbcClient.create(dataSource), mailer, Clock.systemUTC(), new SecureRandom());
        service.initializeSchema();
        return service;
    }
}
