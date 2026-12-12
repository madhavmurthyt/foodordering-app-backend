package com.upgrad.FoodOrderingApp.service.business;

import com.upgrad.FoodOrderingApp.service.dao.RestaurantHoursDao;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantEntity;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantHoursEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class RestaurantHoursService {

    private static final String[] DAY_NAMES = {
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    };

    @Autowired
    private RestaurantHoursDao restaurantHoursDao;

    public List<RestaurantHoursEntity> getHoursForRestaurant(Integer restaurantId) {
        return restaurantHoursDao.getByRestaurantId(restaurantId);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public List<RestaurantHoursEntity> setHours(RestaurantEntity restaurant, List<RestaurantHoursEntity> hoursList) {
        // Delete existing hours and replace
        restaurantHoursDao.deleteByRestaurantId(restaurant.getId());
        for (RestaurantHoursEntity hours : hoursList) {
            hours.setRestaurant(restaurant);
            restaurantHoursDao.save(hours);
        }
        return restaurantHoursDao.getByRestaurantId(restaurant.getId());
    }

    /**
     * Checks whether a restaurant is currently open based on its configured hours.
     * If no hours are configured, considers the restaurant open (default behavior).
     */
    public boolean isCurrentlyOpen(Integer restaurantId) {
        // Java DayOfWeek: MONDAY=1 .. SUNDAY=7; we need Sunday=0 .. Saturday=6
        int todayDow = javaDowToOurDow(LocalDate.now().getDayOfWeek());
        RestaurantHoursEntity todayHours = restaurantHoursDao.getByRestaurantIdAndDay(restaurantId, todayDow);

        if (todayHours == null) {
            // No hours configured — treat as open
            return true;
        }

        if (todayHours.getIsClosed()) {
            return false;
        }

        LocalTime now = LocalTime.now();
        LocalTime open = todayHours.getOpenTime();
        LocalTime close = todayHours.getCloseTime();

        if (open == null || close == null) {
            // If times not set but not marked closed, treat as open
            return true;
        }

        return !now.isBefore(open) && now.isBefore(close);
    }

    public static String getDayName(int dayOfWeek) {
        if (dayOfWeek >= 0 && dayOfWeek <= 6) {
            return DAY_NAMES[dayOfWeek];
        }
        return "Unknown";
    }

    private int javaDowToOurDow(DayOfWeek dow) {
        // Java: MONDAY=1, TUESDAY=2, ..., SUNDAY=7
        // Ours: SUNDAY=0, MONDAY=1, ..., SATURDAY=6
        return dow == DayOfWeek.SUNDAY ? 0 : dow.getValue();
    }
}
