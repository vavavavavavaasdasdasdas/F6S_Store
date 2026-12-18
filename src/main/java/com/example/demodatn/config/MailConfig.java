package com.example.demodatn.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

// Cấu hình hệ thống: MailConfig
@Configuration
public class MailConfig {

    // Xử lý chức năng mail sender
    @Bean
    @ConditionalOnMissingBean(JavaMailSender.class)
    public JavaMailSender javaMailSender(
            @Value("${spring.mail.host:}") String host,
            @Value("${spring.mail.port:587}") int port,
            @Value("${spring.mail.username:}") String username,
            @Value("${spring.mail.password:}") String password,
            @Value("${spring.mail.properties.mail.smtp.auth:true}") String auth,
            @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}") String starttls,
            @Value("${spring.mail.properties.mail.smtp.starttls.required:true}") String starttlsRequired) {
        if (host == null || host.isBlank()) {
            return null;
        }
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setDefaultEncoding("UTF-8");
        sender.setHost(host.trim());
        sender.setPort(port > 0 ? port : 587);
        if (username != null && !username.isBlank()) sender.setUsername(username.trim());
        if (password != null && !password.isBlank()) sender.setPassword(password);
        Properties props = sender.getJavaMailProperties();
        boolean tlsEnabled = "true".equalsIgnoreCase(starttls);
        props.put("mail.smtp.auth", auth);
        props.put("mail.smtp.starttls.enable", String.valueOf(tlsEnabled));
        props.put("mail.smtp.starttls.required", String.valueOf(tlsEnabled && "true".equalsIgnoreCase(starttlsRequired)));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        props.put("mail.debug", "false");
        return sender;
    }
}
