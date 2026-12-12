package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.service.business.RestaurantHoursService;
import com.upgrad.FoodOrderingApp.service.business.RestaurantOwnerService;
import com.upgrad.FoodOrderingApp.service.business.RestaurantService;
import com.upgrad.FoodOrderingApp.service.business.RoleGuard;
import com.upgrad.FoodOrderingApp.service.common.AppUtils;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantEntity;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantHoursEntity;
import com.upgrad.FoodOrderingApp.service.exception.AuthorizationFailedException;
import com.upgrad.FoodOrderingApp.service.exception.RestaurantNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@CrossOrigin
@RestController
public class RestaurantHoursController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private RoleGuard roleGuard;

    @Autowired
    private RestaurantHoursService hoursService;

    @Autowired
    private RestaurantService restaurantService;

    @SuppressWarnings("unchecked")
    @RequestMapping(method = RequestMethod.PUT, path = "/owner/restaurants/{restaurantUuid}/hours",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> setRestaurantHours(
            @RequestHeader("authorization") final String headerParam,
            @PathVariable("restaurantUuid") final String restaurantUuid,
            @RequestBody Map<String, Object> request)
            throws AuthorizationFailedException, RestaurantNotFoundException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        CustomerEntity customer = roleGuard.authorizeRole(accessToken, "RESTAURANT_OWNER");

        // Validate ownership via RestaurantService
        RestaurantEntity restaurant = restaurantService.restaurantByUUID(restaurantUuid);
        if (restaurant.getOwner() == null || !restaurant.getOwner().getId().equals(customer.getId())) {
            throw new AuthorizationFailedException("AUT-001", "You are not authorized to perform this operation");
        }

        List<Map<String, Object>> hoursReq = (List<Map<String, Object>>) request.get("hours");
        if (hoursReq == null || hoursReq.size() != 7) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RHR-001");
            error.put("message", "Exactly 7 day entries required (Sunday=0 through Saturday=6)");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        // Validate all 7 days present (0-6)
        Set<Integer> daysPresent = new HashSet<>();
        List<RestaurantHoursEntity> hoursList = new ArrayList<>();

        for (Map<String, Object> entry : hoursReq) {
            Integer dayOfWeek = ((Number) entry.get("day_of_week")).intValue();
            if (dayOfWeek < 0 || dayOfWeek > 6 || !daysPresent.add(dayOfWeek)) {
                Map<String, Object> error = new HashMap<>();
                error.put("code", "RHR-001");
                error.put("message", "Exactly 7 day entries required (Sunday=0 through Saturday=6)");
                return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
            }

            RestaurantHoursEntity entity = new RestaurantHoursEntity();
            entity.setDayOfWeek(dayOfWeek);
            entity.setIsClosed(entry.get("is_closed") != null && (Boolean) entry.get("is_closed"));

            String openTimeStr = (String) entry.get("open_time");
            String closeTimeStr = (String) entry.get("close_time");
            if (openTimeStr != null) {
                entity.setOpenTime(LocalTime.parse(openTimeStr, TIME_FMT));
            }
            if (closeTimeStr != null) {
                entity.setCloseTime(LocalTime.parse(closeTimeStr, TIME_FMT));
            }

            hoursList.add(entity);
        }

        if (daysPresent.size() != 7) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RHR-001");
            error.put("message", "Exactly 7 day entries required (Sunday=0 through Saturday=6)");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        List<RestaurantHoursEntity> saved = hoursService.setHours(restaurant, hoursList);

        List<Map<String, Object>> hoursDtoList = new ArrayList<>();
        for (RestaurantHoursEntity h : saved) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("day_of_week", h.getDayOfWeek());
            m.put("day_name", RestaurantHoursService.getDayName(h.getDayOfWeek()));
            m.put("open_time", h.getOpenTime() != null ? h.getOpenTime().format(TIME_FMT) : null);
            m.put("close_time", h.getCloseTime() != null ? h.getCloseTime().format(TIME_FMT) : null);
            m.put("is_closed", h.getIsClosed());
            hoursDtoList.add(m);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("restaurant_id", restaurant.getUuid());
        response.put("hours", hoursDtoList);
        response.put("message", "RESTAURANT HOURS UPDATED SUCCESSFULLY");
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @RequestMapping(method = RequestMethod.GET, path = "/restaurants/{restaurantUuid}/hours",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getRestaurantHours(
            @PathVariable("restaurantUuid") final String restaurantUuid)
            throws RestaurantNotFoundException {

        RestaurantEntity restaurant = restaurantService.restaurantByUUID(restaurantUuid);
        List<RestaurantHoursEntity> hours = hoursService.getHoursForRestaurant(restaurant.getId());

        List<Map<String, Object>> hoursDtoList = new ArrayList<>();
        for (RestaurantHoursEntity h : hours) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("day_of_week", h.getDayOfWeek());
            m.put("day_name", RestaurantHoursService.getDayName(h.getDayOfWeek()));
            m.put("open_time", h.getOpenTime() != null ? h.getOpenTime().format(TIME_FMT) : null);
            m.put("close_time", h.getCloseTime() != null ? h.getCloseTime().format(TIME_FMT) : null);
            m.put("is_closed", h.getIsClosed());
            hoursDtoList.add(m);
        }

        boolean currentlyOpen = hoursService.isCurrentlyOpen(restaurant.getId());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("restaurant_id", restaurant.getUuid());
        response.put("restaurant_name", restaurant.getRestaurantName());
        response.put("hours", hoursDtoList);
        response.put("currently_open", currentlyOpen);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }
}
