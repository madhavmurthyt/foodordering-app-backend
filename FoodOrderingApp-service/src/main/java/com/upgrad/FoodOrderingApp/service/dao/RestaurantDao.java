package com.upgrad.FoodOrderingApp.service.dao;

import com.upgrad.FoodOrderingApp.service.entity.CategoryEntity;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantEntity;
import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import java.util.Collection;
import java.util.List;

@Repository
public class RestaurantDao {
    @PersistenceContext
    EntityManager entityManager;

    public List<RestaurantEntity> restaurantsByRating() {
        return entityManager.createNamedQuery("Restaurants.fetchAll").getResultList();
    }

    public List<RestaurantEntity> restaurantsByName(String name) {
        return entityManager.createNamedQuery("Restaurants.getByName").setParameter("name", "%" + name.toLowerCase() + "%").getResultList();
    }

    public RestaurantEntity getRestaurantByID(String restaurantId) {
        try {
            return entityManager.createNamedQuery("Restaurants.getById", RestaurantEntity.class).setParameter("id", restaurantId).getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }

    public List<RestaurantEntity> restaurantByCategory(CategoryEntity categoryEntity) {
        try {
            return entityManager.createNamedQuery("RestaurantCategoryEntity.getRestaurantByCategory", RestaurantEntity.class).setParameter("category", categoryEntity).getResultList();
        } catch (NoResultException e) {
            return null;
        }
    }

    public RestaurantEntity updateRestaurantRating(RestaurantEntity restaurant) {
        try {
            entityManager.merge(restaurant);
            return restaurant;
        } catch (NoResultException e) {
            return null;
        }
    }

    public List<RestaurantEntity> getAllRestaurants(int page, int size) {
        return entityManager.createNamedQuery("Restaurants.fetchAllAdmin", RestaurantEntity.class)
            .setFirstResult(page * size)
            .setMaxResults(size)
            .getResultList();
    }

    public long countAllRestaurants() {
        return (Long) entityManager.createNamedQuery("Restaurants.countAll").getSingleResult();
    }

    public RestaurantEntity getRestaurantByUuid(String uuid) {
        try {
            return entityManager.createNamedQuery("Restaurants.getById", RestaurantEntity.class)
                .setParameter("id", uuid)
                .getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }

    public RestaurantEntity updateRestaurant(RestaurantEntity restaurant) {
        return entityManager.merge(restaurant);
    }

    public RestaurantEntity saveRestaurant(RestaurantEntity restaurant) {
        entityManager.persist(restaurant);
        return restaurant;
    }

    public void addRestaurantItem(Integer restaurantId, Integer itemId) {
        entityManager.createNativeQuery("INSERT INTO restaurant_item (restaurant_id, item_id) VALUES (:rid, :iid)")
            .setParameter("rid", restaurantId)
            .setParameter("iid", itemId)
            .executeUpdate();
    }

    public void removeRestaurantItem(Integer restaurantId, Integer itemId) {
        entityManager.createNativeQuery("DELETE FROM restaurant_item WHERE restaurant_id = :rid AND item_id = :iid")
            .setParameter("rid", restaurantId)
            .setParameter("iid", itemId)
            .executeUpdate();
    }

    /**
     * Find active restaurants that have at least one category whose UUID is in the given collection.
     */
    public List<RestaurantEntity> getRestaurantsByCategoryUuids(Collection<String> categoryUuids) {
        return entityManager.createQuery(
            "SELECT DISTINCT r FROM RestaurantEntity r " +
            "JOIN r.restaurantCategoryEntitySet rc " +
            "WHERE r.status = 'ACTIVE' AND rc.categoryEntity.uuid IN :uuids " +
            "ORDER BY r.customerRating DESC", RestaurantEntity.class)
            .setParameter("uuids", categoryUuids)
            .getResultList();
    }
}