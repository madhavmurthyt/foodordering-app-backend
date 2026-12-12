package com.upgrad.FoodOrderingApp.service.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalTime;

@Entity
@Table(name = "restaurant_hours", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"restaurant_id", "day_of_week"})
})
@NamedQueries({
    @NamedQuery(name = "RestaurantHours.byRestaurantId",
        query = "SELECT rh FROM RestaurantHoursEntity rh WHERE rh.restaurant.id = :restaurantId ORDER BY rh.dayOfWeek"),
    @NamedQuery(name = "RestaurantHours.byRestaurantIdAndDay",
        query = "SELECT rh FROM RestaurantHoursEntity rh WHERE rh.restaurant.id = :restaurantId AND rh.dayOfWeek = :dayOfWeek")
})
public class RestaurantHoursEntity implements Serializable {

    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "restaurant_id", nullable = false)
    @NotNull
    private RestaurantEntity restaurant;

    @Column(name = "day_of_week", nullable = false)
    @NotNull
    private Integer dayOfWeek;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "is_closed", nullable = false)
    @NotNull
    private Boolean isClosed = false;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RestaurantEntity getRestaurant() {
        return restaurant;
    }

    public void setRestaurant(RestaurantEntity restaurant) {
        this.restaurant = restaurant;
    }

    public Integer getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(Integer dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public void setOpenTime(LocalTime openTime) {
        this.openTime = openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(LocalTime closeTime) {
        this.closeTime = closeTime;
    }

    public Boolean getIsClosed() {
        return isClosed;
    }

    public void setIsClosed(Boolean isClosed) {
        this.isClosed = isClosed;
    }
}
