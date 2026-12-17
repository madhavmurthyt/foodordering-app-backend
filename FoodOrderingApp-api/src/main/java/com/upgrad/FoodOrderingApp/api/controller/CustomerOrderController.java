package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.service.business.CustomerService;
import com.upgrad.FoodOrderingApp.service.business.OrderService;
import com.upgrad.FoodOrderingApp.service.common.AppUtils;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import com.upgrad.FoodOrderingApp.service.entity.OrderEntity;
import com.upgrad.FoodOrderingApp.service.entity.OrderItemEntity;
import com.upgrad.FoodOrderingApp.service.exception.AuthorizationFailedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@CrossOrigin
@RestController
@RequestMapping("/customer/orders")
public class CustomerOrderController {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private OrderService orderService;

    /**
     * GET /customer/orders — paginated order history for the logged-in customer, newest first.
     */
    @RequestMapping(method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getOrderHistory(
            @RequestHeader("authorization") final String headerParam,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size)
            throws AuthorizationFailedException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        final CustomerEntity customer = customerService.getCustomer(accessToken);

        // Cap page size at 50
        if (size > 50) size = 50;
        if (size < 1) size = 10;
        if (page < 0) page = 0;

        List<OrderEntity> orders = orderService.getOrdersByCustomerPaginated(customer.getUuid(), page, size);
        long totalItems = orderService.countOrdersForCustomer(customer.getUuid());
        int totalPages = (int) Math.ceil((double) totalItems / size);

        List<Map<String, Object>> orderList = new ArrayList<>();
        for (OrderEntity order : orders) {
            orderList.add(mapOrderSummary(order));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("orders", orderList);
        response.put("page", page);
        response.put("size", size);
        response.put("total_items", totalItems);
        response.put("total_pages", totalPages);

        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    /**
     * GET /customer/orders/{orderId} — full detail for a specific order.
     * Verifies the order belongs to the requesting customer.
     */
    @RequestMapping(path = "/{orderId}", method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getOrderDetail(
            @RequestHeader("authorization") final String headerParam,
            @PathVariable("orderId") final String orderId)
            throws AuthorizationFailedException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        final CustomerEntity customer = customerService.getCustomer(accessToken);

        OrderEntity order = orderService.getOrderByUuid(orderId);
        if (order == null) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("code", "ONF-001");
            error.put("message", "Order not found");
            return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
        }

        // Verify order belongs to this customer (ADMIN can view any order)
        if (!"ADMIN".equals(customer.getRole())) {
            if (order.getCustomer() == null || !order.getCustomer().getUuid().equals(customer.getUuid())) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("code", "ONF-002");
                error.put("message", "You are not authorized to view this order");
                return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
            }
        }

        Map<String, Object> result = mapOrderDetail(order);
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    private Map<String, Object> mapOrderSummary(OrderEntity order) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", order.getUuid());
        map.put("restaurant_name", order.getRestaurant() != null ? order.getRestaurant().getRestaurantName() : null);

        List<Map<String, Object>> items = new ArrayList<>();
        for (OrderItemEntity oi : order.getItems()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("item_name", oi.getItem().getItemName());
            item.put("quantity", oi.getQuantity());
            item.put("price", oi.getPrice());
            items.add(item);
        }
        map.put("items", items);
        map.put("total", order.getBill());
        map.put("status", order.getStatus());
        map.put("created_at", order.getDate() != null ? order.getDate().toString() : null);
        return map;
    }

    private Map<String, Object> mapOrderDetail(OrderEntity order) {
        Map<String, Object> map = mapOrderSummary(order);
        map.put("discount", order.getDiscount());

        if (order.getAddress() != null) {
            Map<String, Object> addr = new LinkedHashMap<>();
            addr.put("flat_building_name", order.getAddress().getFlatBuilNo());
            addr.put("locality", order.getAddress().getLocality());
            addr.put("city", order.getAddress().getCity());
            addr.put("pincode", order.getAddress().getPincode());
            map.put("address", addr);
        }

        if (order.getPayment() != null) {
            map.put("payment", order.getPayment().getPaymentName());
        } else {
            map.put("payment", null);
        }

        return map;
    }
}
