package com.upgrad.FoodOrderingApp.service.dao;

import com.upgrad.FoodOrderingApp.service.entity.PasswordResetTokenEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public class PasswordResetTokenDao {

    @PersistenceContext
    private EntityManager entityManager;

    public PasswordResetTokenEntity save(PasswordResetTokenEntity token) {
        entityManager.persist(token);
        return token;
    }

    public PasswordResetTokenEntity findByTokenHash(String tokenHash) {
        try {
            return entityManager.createQuery(
                    "SELECT t FROM PasswordResetTokenEntity t WHERE t.tokenHash = :hash",
                    PasswordResetTokenEntity.class)
                .setParameter("hash", tokenHash)
                .getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }

    public long countRecentByCustomer(Integer customerId, LocalDateTime since) {
        return (Long) entityManager.createQuery(
                "SELECT COUNT(t) FROM PasswordResetTokenEntity t WHERE t.customer.id = :cid AND t.createdAt >= :since")
            .setParameter("cid", customerId)
            .setParameter("since", since)
            .getSingleResult();
    }
}
