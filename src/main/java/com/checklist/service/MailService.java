package com.checklist.service;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.util.Properties;

/**
 * Sends email over SMTP. Settings are read from environment variables (or -D system properties of the same name),
 * never from files committed to Git:
 *   SMTP_HOST (required), SMTP_PORT (default 587), SMTP_USERNAME, SMTP_PASSWORD, SMTP_FROM (required),
 *   SMTP_STARTTLS (default true), SMTP_SSL (default false), SMTP_AUTH (default true when SMTP_USERNAME is set).
 * If SMTP_HOST or SMTP_FROM is missing, isConfigured() is false and nothing is sent.
 */
public class MailService {

    public static class MailException extends Exception {
        public MailException(String m, Throwable cause) { super(m, cause); }
    }

    static String setting(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) v = System.getProperty(name);
        return v == null || v.isBlank() ? null : v.trim();
    }

    public boolean isConfigured() {
        return setting("SMTP_HOST") != null && setting("SMTP_FROM") != null;
    }

    public void send(String to, String subject, String textBody) throws MailException {
        if (!isConfigured()) throw new MailException("SMTP is not configured", null);
        String host = setting("SMTP_HOST");
        String port = setting("SMTP_PORT") == null ? "587" : setting("SMTP_PORT");
        String user = setting("SMTP_USERNAME");
        String pass = setting("SMTP_PASSWORD");
        boolean auth = setting("SMTP_AUTH") != null ? Boolean.parseBoolean(setting("SMTP_AUTH")) : user != null;
        boolean starttls = setting("SMTP_STARTTLS") == null || Boolean.parseBoolean(setting("SMTP_STARTTLS"));
        boolean ssl = Boolean.parseBoolean(setting("SMTP_SSL"));

        Properties p = new Properties();
        p.put("mail.smtp.host", host);
        p.put("mail.smtp.port", port);
        p.put("mail.smtp.auth", String.valueOf(auth));
        p.put("mail.smtp.starttls.enable", String.valueOf(starttls && !ssl));
        p.put("mail.smtp.starttls.required", String.valueOf(starttls && !ssl));
        p.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "15000");
        p.put("mail.smtp.writetimeout", "15000");

        Session session = auth
                ? Session.getInstance(p, new Authenticator() {
                    @Override protected PasswordAuthentication getPasswordAuthentication() { return new PasswordAuthentication(user, pass); }
                })
                : Session.getInstance(p);
        try {
            MimeMessage m = new MimeMessage(session);
            m.setFrom(new InternetAddress(setting("SMTP_FROM")));
            m.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, true));
            m.setSubject(subject, "UTF-8");
            m.setText(textBody, "UTF-8");
            Transport.send(m);
        } catch (MessagingException e) {
            throw new MailException("Email could not be sent: " + e.getClass().getSimpleName(), e);
        }
    }
}
