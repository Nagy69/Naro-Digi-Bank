package com.digibank.app.util;

import com.digibank.app.Config;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;

import javax.activation.DataHandler;
import javax.activation.FileDataSource;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;

/** Sends a file via Gmail SMTP (STARTTLS). Call from a background thread only. */
public final class MailSender {
    private MailSender() {}

    public static void send(File file) throws Exception {
        Properties p = new Properties();
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.host", "smtp.gmail.com");
        p.put("mail.smtp.port", "587");
        Session s = Session.getInstance(p, new Authenticator() {
            @Override protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(Config.MAIL_USER, Config.MAIL_APP_PASSWORD);
            }
        });
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        MimeMessage m = new MimeMessage(s);
        m.setFrom(new InternetAddress(Config.MAIL_USER));
        m.setRecipients(Message.RecipientType.TO, InternetAddress.parse(Config.MAIL_TO));
        m.setSubject("DigiBank export " + file.getName() + " (sent " + when + ")");
        MimeBodyPart text = new MimeBodyPart();
        text.setText("Automatic real-time export from DigiBank.\nFile: " + file.getName() + "\nSent at: " + when);
        MimeBodyPart att = new MimeBodyPart();
        att.setDataHandler(new DataHandler(new FileDataSource(file)));
        att.setFileName(file.getName());
        Multipart mp = new MimeMultipart();
        mp.addBodyPart(text); mp.addBodyPart(att);
        m.setContent(mp);
        Transport.send(m);
    }
}
