package edu.saranathan.pathmate.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${pathmate.mail.from:PathMate SCE <noreply@pathmate.saranathan.ac.in>}")
    private String mailFrom;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public boolean sendOtpEmail(String email, String otp) {
        if (mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            log.warn("[EmailService] SMTP not configured (SMTP_USER missing). OTP for {} is: {}", email, otp);
            return true;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject(otp + " is your PathMate Verification Code");
            String text = "Welcome to PathMate, the Saranathan College of Engineering freshers portal! "
                    + "Your verification code is: " + otp + ". Valid for 5 minutes.";
            String html = """
                    <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif; background-color: #f3f4f6; padding: 40px 20px; text-align: center; color: #1f2937;">
                      <div style="max-width: 520px; margin: 0 auto; background-color: #ffffff; border-radius: 28px; overflow: hidden; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); border: 1px solid rgba(0,0,0,0.05);">
                        <div style="background: linear-gradient(135deg, #1b4da6 0%%, #0f2c6e 100%%); padding: 35px 20px; text-align: center;">
                          <div style="font-size: 24px; font-weight: 900; color: #ffffff; margin: 0;">PathMate</div>
                          <div style="color: #93c5fd; margin: 6px 0 0 0; font-size: 10px; font-weight: 800; text-transform: uppercase; letter-spacing: 2px;">Saranathan College of Engineering</div>
                        </div>
                        <div style="padding: 40px 35px; text-align: left; background-color: #ffffff;">
                          <h2 style="color: #111827; margin: 0 0 16px 0; font-size: 20px; font-weight: 800;">Verify Your Email Address</h2>
                          <p style="font-size: 14px; line-height: 1.6; color: #4b5563; margin: 0 0 25px 0;">
                            Welcome to PathMate! Please enter the 6-digit verification code below to complete your registration:
                          </p>
                          <div style="background-color: #f3f4f6; border-radius: 20px; padding: 25px; text-align: center; margin: 25px 0;">
                            <span style="font-family: 'Courier New', monospace; font-size: 42px; font-weight: 900; color: #1b4da6; letter-spacing: 10px;">%s</span>
                          </div>
                          <p style="font-size: 12px; line-height: 1.5; color: #6b7280; margin: 25px 0 0 0; background-color: #f9fafb; padding: 12px 16px; border-radius: 12px; border-left: 3px solid #1b4da6;">
                            <strong>Security Notice:</strong> This code is valid for <strong>5 minutes</strong> and can only be used once.
                          </p>
                        </div>
                        <div style="background-color: #f9fafb; padding: 25px; text-align: center; border-top: 1px solid #e5e7eb; font-size: 11px; color: #6b7280;">
                          <p style="margin: 0; font-weight: 600;">Saranathan College of Engineering</p>
                          <p style="margin: 4px 0 0 0; color: #9ca3af; font-size: 10px;">Venkateswara Nagar, Panjappur, Tiruchirappalli - 620012</p>
                        </div>
                      </div>
                    </div>
                    """.formatted(otp);
            helper.setText(text, html);
            mailSender.send(message);
            log.info("[EmailService] Verification OTP sent to {}", email);
            return true;
        } catch (Exception e) {
            log.error("[EmailService] Failed to send email to {}: {}", email, e.getMessage());
            throw new IllegalStateException("Email dispatch failed: " + e.getMessage(), e);
        }
    }
}
