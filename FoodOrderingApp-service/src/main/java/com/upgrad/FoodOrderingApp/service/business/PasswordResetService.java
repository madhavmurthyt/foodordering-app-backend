package com.upgrad.FoodOrderingApp.service.business;

import com.upgrad.FoodOrderingApp.service.dao.CustomerDao;
import com.upgrad.FoodOrderingApp.service.dao.PasswordResetTokenDao;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import com.upgrad.FoodOrderingApp.service.entity.PasswordResetTokenEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class PasswordResetService {

    private static final int TOKEN_EXPIRY_HOURS = 1;
    private static final int MAX_REQUESTS_PER_HOUR = 3;

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private PasswordResetTokenDao tokenDao;

    @Autowired
    private PasswordCryptographyProvider passwordCryptographyProvider;

    @Transactional(propagation = Propagation.REQUIRED)
    public String createResetToken(String email) {
        CustomerEntity customer = customerDao.getCustomerByEmail(email);
        if (customer == null) {
            return null;
        }

        long recentCount = tokenDao.countRecentByCustomer(
                customer.getId(), LocalDateTime.now().minusHours(1));
        if (recentCount >= MAX_REQUESTS_PER_HOUR) {
            return null;
        }

        String rawToken = UUID.randomUUID().toString();
        String tokenHash = sha256(rawToken);

        PasswordResetTokenEntity tokenEntity = new PasswordResetTokenEntity();
        tokenEntity.setCustomer(customer);
        tokenEntity.setTokenHash(tokenHash);
        tokenEntity.setExpiresAt(LocalDateTime.now().plusHours(TOKEN_EXPIRY_HOURS));
        tokenDao.save(tokenEntity);

        return rawToken;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public CustomerEntity resetPassword(String rawToken, String newPassword) {
        String tokenHash = sha256(rawToken);
        PasswordResetTokenEntity tokenEntity = tokenDao.findByTokenHash(tokenHash);

        if (tokenEntity == null) {
            return null;
        }
        if (tokenEntity.getUsed()) {
            return null;
        }
        if (tokenEntity.getExpiresAt().isBefore(LocalDateTime.now())) {
            return null;
        }

        CustomerEntity customer = tokenEntity.getCustomer();
        String[] encrypted = passwordCryptographyProvider.encrypt(newPassword);
        customer.setSalt(encrypted[0]);
        customer.setPassword(encrypted[1]);
        customerDao.updateCustomer(customer);

        tokenEntity.setUsed(true);

        return customer;
    }

    static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
