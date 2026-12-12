package com.upgrad.FoodOrderingApp.service.dao;

import com.upgrad.FoodOrderingApp.service.entity.RestaurantHoursEntity;
import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import java.util.List;

@Repository
public class RestaurantHoursDao {

    @PersistenceContext
    private EntityManager entityManager;

    public List<RestaurantHoursEntity> getByRestaurantId(Integer restaurantId) {
        return entityManager.createNamedQuery("RestaurantHours.byRestaurantId", RestaurantHoursEntity.class)
            .setParameter("restaurantId", restaurantId)
            .getResultList();
    }

    public RestaurantHoursEntity getByRestaurantIdAndDay(Integer restaurantId, int dayOfWeek) {
        try {
            return entityManager.createNamedQuery("RestaurantHours.byRestaurantIdAndDay", RestaurantHoursEntity.class)
                .setParameter("restaurantId", restaurantId)
                .setParameter("dayOfWeek", dayOfWeek)
                .getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }

    public RestaurantHoursEntity save(RestaurantHoursEntity entity) {
        entityManager.persist(entity);
        return entity;
    }

    public RestaurantHoursEntity update(RestaurantHoursEntity entity) {
        return entityManager.merge(entity);
    }

    public void deleteByRestaurantId(Integer restaurantId) {
        entityManager.createQuery("DELETE FROM RestaurantHoursEntity rh WHERE rh.restaurant.id = :restaurantId")
            .setParameter("restaurantId", restaurantId)
            .executeUpdate();
    }
}
