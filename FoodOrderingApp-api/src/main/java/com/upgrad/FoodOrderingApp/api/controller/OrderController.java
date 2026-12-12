package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.api.model.*;
import com.upgrad.FoodOrderingApp.service.business.*;
import com.upgrad.FoodOrderingApp.service.common.AppUtils;
import com.upgrad.FoodOrderingApp.service.entity.*;
import com.upgrad.FoodOrderingApp.service.exception.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import com.upgrad.FoodOrderingApp.service.dao.OrderDao;
//Allowsto specify a flexible way what kind of cross domain requests are authorized
@CrossOrigin
@RestController
@RequestMapping("/order")
public class OrderController {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private AddressService addressService;

    @Autowired
    private RestaurantService restaurantService;

    @Autowired
    private ItemService itemService;

    @Autowired
    private OrderDao orderDao;

    @Autowired
    private RoleGuard roleGuard;

    @Autowired
    private RestaurantHoursService restaurantHoursService;

    private static final List<String> ORDER_STATUS_FLOW = List.of(
        "PLACED", "CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED"
    );

    /**
     * Method takes customers access token and retrieves a list of all of the customer's orders
     *
     * @param headerParam Customer's access token as request header parameter
     * @return ResponseEntity with list of all of the customer's orders
     * @throws AuthorizationFailedException on invalid/incorrect access token
     */
    @CrossOrigin
    @RequestMapping(path = "", method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerOrderResponse> getOrders(@RequestHeader("authorization") final String headerParam) throws AuthorizationFailedException {

        // Get Bearer Authorization Token
        final String accessToken = AppUtils.getBearerAuthToken(headerParam);

        // Get Customer from Authorization Token
        final CustomerEntity customerEntity = customerService.getCustomer(accessToken);
        CustomerOrderResponse response = new CustomerOrderResponse();

        // Get orders for customer as OrderEntities
        List<OrderEntity> orderEntities = orderService.getOrdersByCustomers(customerEntity.getUuid());

        // Map order entities to order list response
        orderEntities.forEach(orderEntity -> {
            OrderList orderList = new OrderList()
                .id(UUID.fromString(orderEntity.getUuid()))
                .customer(new OrderListCustomer()
                    .id(UUID.fromString(orderEntity.getCustomer().getUuid()))
                    .firstName(orderEntity.getCustomer().getFirstName())
                    .lastName(orderEntity.getCustomer().getLastName())
                    .emailAddress(orderEntity.getCustomer().getEmail())
                    .contactNumber(orderEntity.getCustomer().getContactNumber()))
                .bill(BigDecimal.valueOf(orderEntity.getBill()))
                .discount(BigDecimal.valueOf(orderEntity.getDiscount()))
                .date(orderEntity.getDate().toString())
                .address(new OrderListAddress()
                    .id(UUID.fromString(orderEntity.getAddress().getUuid()))
                    .flatBuildingName(orderEntity.getAddress().getFlatBuilNo())
                    .locality(orderEntity.getAddress().getLocality())
                    .city(orderEntity.getAddress().getCity())
                    .pincode(orderEntity.getAddress().getPincode()));
            if (orderEntity.getAddress().getState() != null) {
                orderList.getAddress().state(new OrderListAddressState()
                    .id(UUID.fromString(orderEntity.getAddress().getState().getUuid()))
                    .stateName(orderEntity.getAddress().getState().getStateName()));
            }
            if (orderEntity.getCoupon() != null) {
                orderList.coupon(new OrderListCoupon()
                    .id(UUID.fromString(orderEntity.getCoupon().getUuid()))
                    .couponName(orderEntity.getCoupon().getCouponName())
                    .percent(orderEntity.getCoupon().getPercent()));
            }
            if (orderEntity.getPayment() != null) {
                orderList.payment(new OrderListPayment()
                    .id(UUID.fromString(orderEntity.getPayment().getUuid()))
                    .paymentName(orderEntity.getPayment().getPaymentName()));
            }
            orderEntity.getItems().forEach(orderItemEntity -> {
                orderList.addItemQuantitiesItem(new ItemQuantityResponse()
                    .item(new ItemQuantityResponseItem()
                        .id(UUID.fromString(orderItemEntity.getItem().getUuid()))
                        .itemName(orderItemEntity.getItem().getItemName())
                        .itemPrice(orderItemEntity.getItem().getPrice())
                        .type(ItemQuantityResponseItem.TypeEnum.fromValue(orderItemEntity.getItem().getType().toString())))
                    .price(orderItemEntity.getPrice())
                    .quantity(orderItemEntity.getQuantity()));
            });
            response.addOrdersItem(orderList);
        });

        // Return response with right HttpStatus
        if (response.getOrders() == null || response.getOrders().isEmpty()) {
            return new ResponseEntity<CustomerOrderResponse>(response, HttpStatus.NO_CONTENT);
        } else {
            return new ResponseEntity<CustomerOrderResponse>(response, HttpStatus.OK);
        }
    }
   /**
   *Method saves the order details
   *@return ResponseEntity of Order
   *@throws AuthorizationFailedException on invalid/incorrect access token
   *@throws AddressNotFoundException on incorrect/invalid/non-existent Address
   *@throws RestaurantNotFoundException on incorrect/invalid/non-existent Restaurant 
   *@throws CouponNotFoundException on incorrect/invalid/non-existent coupon name
   *@throws PaymentMethodNotFoundException on incorrect/invalid PaymentMethod
   *@throws ItemNotFoundException on incorrect/invalid item name
   **/
    @CrossOrigin
    @RequestMapping(method = RequestMethod.POST, path = "", consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SaveOrderResponse> saveOrder(@RequestHeader("authorization") final String authorization,
                                                       @RequestBody(required = false) final SaveOrderRequest saveOrderRequest)
        throws AuthorizationFailedException, AddressNotFoundException, RestaurantNotFoundException, CouponNotFoundException, PaymentMethodNotFoundException, ItemNotFoundException {
        final String accessToken = AppUtils.getBearerAuthToken(authorization);
        final CustomerEntity customerEntity = customerService.getCustomer(accessToken);
        OrderEntity orderEntity = new OrderEntity();
        orderEntity.setUuid(UUID.randomUUID().toString());
        orderEntity.setBill(saveOrderRequest.getBill().doubleValue());
        if (saveOrderRequest.getCouponId() != null) {
            CouponEntity couponEntity = orderService.getCouponByCouponId(saveOrderRequest.getCouponId().toString());
            orderEntity.setCoupon(couponEntity);
        } else {
            orderEntity.setCoupon(null);
        }
        if (saveOrderRequest.getDiscount() != null) {
            orderEntity.setDiscount(saveOrderRequest.getDiscount().doubleValue());
        } else {
            orderEntity.setDiscount(BigDecimal.ZERO.doubleValue());
        }
        orderEntity.setDate(LocalDateTime.now());
        if (saveOrderRequest.getPaymentId() != null) {
            PaymentEntity paymentEntity = paymentService.getPaymentByUUID(saveOrderRequest.getPaymentId().toString());
            orderEntity.setPayment(paymentEntity);
        } else {
            orderEntity.setPayment(null);
        }
        orderEntity.setCustomer(customerEntity);
        AddressEntity addressEntity = addressService.getAddressByUUID(saveOrderRequest.getAddressId(), customerEntity);
        orderEntity.setAddress(addressEntity);
        RestaurantEntity restaurantEntity = restaurantService.restaurantByUUID(saveOrderRequest.getRestaurantId().toString());

        // Check if restaurant is currently open
        if (!restaurantHoursService.isCurrentlyOpen(restaurantEntity.getId())) {
            SaveOrderResponse closedResponse = new SaveOrderResponse();
            closedResponse.setStatus("FAILED");
            closedResponse.setId(null);
            Map<String, Object> errorMap = new HashMap<>();
            errorMap.put("code", "RHR-002");
            errorMap.put("message", "Restaurant is currently closed");
            return new ResponseEntity(errorMap, HttpStatus.BAD_REQUEST);
        }

        orderEntity.setRestaurant(restaurantEntity);
        OrderEntity savedOrderEntity = orderService.saveOrder(orderEntity);
        List<ItemQuantity> itemQuantities = saveOrderRequest.getItemQuantities();
        List<OrderItemEntity> orderItemEntities = new ArrayList<>();
        for (ItemQuantity itemQuantity : itemQuantities) {
            OrderItemEntity orderedItem = new OrderItemEntity();
            ItemEntity itemEntity = itemService.getItemById(itemQuantity.getItemId().toString());
            orderedItem.setOrder(savedOrderEntity);
            orderedItem.setItem(itemEntity);
            orderedItem.setQuantity(itemQuantity.getQuantity());
            orderedItem.setPrice(itemQuantity.getPrice());
            orderItemEntities.add(orderedItem);
            orderService.saveOrderItem(orderedItem);
        }
        SaveOrderResponse saveOrderResponse = new SaveOrderResponse();
        saveOrderResponse.setStatus("ORDER SUCCESSFULLY PLACED");
        saveOrderResponse.setId(savedOrderEntity.getUuid());
        return new ResponseEntity<>(saveOrderResponse, HttpStatus.CREATED);
    }


    /***
     * Method takes customer's access token and a coupon name  as inputs and the returns the coupon details
     *
     * @param headerParam Customer's access token as request paremeter
     * @param couponName  Coupon name
     * @return ResponseEntity with details of the matching coupon
     * @throws AuthorizationFailedException on incorrect/invalid access token
     * @throws CouponNotFoundException      on incorrect/invalid/non-existent coupon name
     */
    @CrossOrigin
    @RequestMapping(path = "/coupon/{coupon_name}", method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CouponDetailsResponse> getCoupon(@RequestHeader("authorization") final String headerParam, @PathVariable("coupon_name") final String couponName) throws AuthorizationFailedException, CouponNotFoundException {

        // Get Bearer Authorization Token
        final String accessToken = AppUtils.getBearerAuthToken(headerParam);

        // Get Customer from Authorization Token
        final CustomerEntity customerEntity = customerService.getCustomer(accessToken);

        // Get coupon details from the database (By Name)
        final CouponEntity coupon = orderService.getCouponByCouponName(couponName);

        // Map coupon details to coupon details response
        CouponDetailsResponse response = new CouponDetailsResponse();
        response.id(UUID.fromString(coupon.getUuid())).couponName(coupon.getCouponName()).percent(coupon.getPercent());
        return new ResponseEntity<CouponDetailsResponse>(response, HttpStatus.OK);
    }

    @CrossOrigin
    @RequestMapping(path = "/{orderUuid}/status", method = RequestMethod.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getOrderStatus(
            @RequestHeader(value = "authorization", required = false) final String headerParam,
            @PathVariable("orderUuid") final String orderUuid) throws AuthorizationFailedException {

        if (headerParam != null && !headerParam.isBlank()) {
            final String accessToken = AppUtils.getBearerAuthToken(headerParam);
            customerService.getCustomer(accessToken);
        }

        OrderEntity order = orderDao.getOrderByUuid(orderUuid);
        if (order == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "ONF-001");
            error.put("message", "Order not found");
            return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", order.getUuid());
        result.put("status", order.getStatus());
        result.put("status_updated_at", order.getStatusUpdatedAt() != null ? order.getStatusUpdatedAt().toString() : null);
        result.put("date", order.getDate().toString());
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    @CrossOrigin
    @RequestMapping(path = "/{orderUuid}/status", method = RequestMethod.PUT,
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<Map<String, Object>> updateOrderStatus(
            @RequestHeader("authorization") final String headerParam,
            @PathVariable("orderUuid") final String orderUuid,
            @RequestBody Map<String, Object> request) throws AuthorizationFailedException {

        final String accessToken = AppUtils.getBearerAuthToken(headerParam);
        CustomerEntity customer = customerService.getCustomer(accessToken);

        if (!"ADMIN".equals(customer.getRole()) && !"RESTAURANT_OWNER".equals(customer.getRole())) {
            throw new AuthorizationFailedException("AUT-001", "You are not authorized to perform this operation");
        }

        OrderEntity order = orderDao.getOrderByUuid(orderUuid);
        if (order == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "ONF-001");
            error.put("message", "Order not found");
            return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
        }

        String newStatus = (String) request.get("status");
        if (newStatus == null || !ORDER_STATUS_FLOW.contains(newStatus)) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "OST-001");
            error.put("message", "Invalid status. Valid: " + ORDER_STATUS_FLOW);
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        int currentIdx = ORDER_STATUS_FLOW.indexOf(order.getStatus());
        int newIdx = ORDER_STATUS_FLOW.indexOf(newStatus);
        if (newIdx <= currentIdx) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "OST-002");
            error.put("message", "Cannot move status backward. Current: " + order.getStatus());
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        order.setStatus(newStatus);
        order.setStatusUpdatedAt(LocalDateTime.now());
        orderDao.updateOrder(order);

        Map<String, Object> result = new HashMap<>();
        result.put("id", order.getUuid());
        result.put("status", order.getStatus());
        result.put("status_updated_at", order.getStatusUpdatedAt().toString());
        result.put("message", "ORDER STATUS UPDATED SUCCESSFULLY");
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    @SuppressWarnings("unchecked")
    @CrossOrigin
    @RequestMapping(method = RequestMethod.POST, path = "/guest",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<Map<String, Object>> guestOrder(
            @RequestBody Map<String, Object> request)
            throws RestaurantNotFoundException, PaymentMethodNotFoundException, ItemNotFoundException,
                   AddressNotFoundException, SaveAddressException, CouponNotFoundException {

        String guestName = (String) request.get("guest_name");
        String guestEmail = (String) request.get("guest_email");
        String guestPhone = (String) request.get("guest_phone");

        if ((guestEmail == null || guestEmail.isBlank()) && (guestPhone == null || guestPhone.isBlank())) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "GCO-001");
            error.put("message", "guest_email or guest_phone is required");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        Map<String, Object> addressMap = (Map<String, Object>) request.get("address");
        if (addressMap == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "GCO-002");
            error.put("message", "Inline address is required for guest orders");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        String flat = (String) addressMap.getOrDefault("flat_buil_number", "");
        String locality = (String) addressMap.getOrDefault("locality", "");
        String city = (String) addressMap.getOrDefault("city", "");
        String pincode = (String) addressMap.getOrDefault("pincode", "");
        String stateUuid = (String) addressMap.get("state_uuid");

        if (city == null || city.isBlank() || pincode == null || pincode.isBlank() || stateUuid == null || stateUuid.isBlank()) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "GCO-003");
            error.put("message", "Address must include city, pincode, and state_uuid");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        StateEntity state = addressService.getStateByUUID(stateUuid);

        AddressEntity address = new AddressEntity(UUID.randomUUID().toString(), flat, locality, city, pincode, state);
        address.setActive(1);
        addressService.saveAddress(address, state);

        String restaurantId = (String) request.get("restaurant_id");
        if (restaurantId == null || restaurantId.isBlank()) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RNF-001");
            error.put("message", "restaurant_id is required");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }
        RestaurantEntity restaurant = restaurantService.restaurantByUUID(restaurantId);

        // Check if restaurant is currently open
        if (!restaurantHoursService.isCurrentlyOpen(restaurant.getId())) {
            Map<String, Object> errorMap = new HashMap<>();
            errorMap.put("code", "RHR-002");
            errorMap.put("message", "Restaurant is currently closed");
            return new ResponseEntity<>(errorMap, HttpStatus.BAD_REQUEST);
        }

        OrderEntity orderEntity = new OrderEntity();
        orderEntity.setUuid(UUID.randomUUID().toString());
        orderEntity.setBill(request.get("bill") != null ? ((Number) request.get("bill")).doubleValue() : 0.0);
        orderEntity.setDiscount(request.get("discount") != null ? ((Number) request.get("discount")).doubleValue() : 0.0);
        orderEntity.setDate(LocalDateTime.now());
        orderEntity.setRestaurant(restaurant);
        orderEntity.setAddress(address);
        orderEntity.setCustomer(null);
        orderEntity.setGuestName(guestName);
        orderEntity.setGuestEmail(guestEmail);
        orderEntity.setGuestPhone(guestPhone);

        if (request.get("payment_id") != null) {
            PaymentEntity payment = paymentService.getPaymentByUUID((String) request.get("payment_id"));
            orderEntity.setPayment(payment);
        }
        if (request.get("coupon_id") != null) {
            CouponEntity coupon = orderService.getCouponByCouponId((String) request.get("coupon_id"));
            orderEntity.setCoupon(coupon);
        }

        OrderEntity savedOrder = orderService.saveOrder(orderEntity);

        List<Map<String, Object>> itemsReq = (List<Map<String, Object>>) request.get("item_quantities");
        if (itemsReq != null) {
            for (Map<String, Object> iq : itemsReq) {
                OrderItemEntity orderedItem = new OrderItemEntity();
                ItemEntity item = itemService.getItemById((String) iq.get("item_id"));
                orderedItem.setOrder(savedOrder);
                orderedItem.setItem(item);
                orderedItem.setQuantity(((Number) iq.get("quantity")).intValue());
                orderedItem.setPrice(((Number) iq.get("price")).intValue());
                orderService.saveOrderItem(orderedItem);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", savedOrder.getUuid());
        result.put("status", "ORDER SUCCESSFULLY PLACED");
        result.put("message", "Track your order at GET /api/order/" + savedOrder.getUuid() + "/status");
        return new ResponseEntity<>(result, HttpStatus.CREATED);
    }

}
