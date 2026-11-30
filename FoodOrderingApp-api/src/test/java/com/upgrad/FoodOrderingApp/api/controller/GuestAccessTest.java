package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.service.business.CategoryService;
import com.upgrad.FoodOrderingApp.service.business.CustomerService;
import com.upgrad.FoodOrderingApp.service.business.ItemService;
import com.upgrad.FoodOrderingApp.service.business.RestaurantService;
import com.upgrad.FoodOrderingApp.service.entity.CategoryEntity;
import com.upgrad.FoodOrderingApp.service.entity.RestaurantEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;

import com.upgrad.FoodOrderingApp.service.entity.AddressEntity;
import com.upgrad.FoodOrderingApp.service.entity.StateEntity;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@SpringBootTest
@AutoConfigureMockMvc
public class GuestAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RestaurantService mockRestaurantService;

    @MockBean
    private CategoryService mockCategoryService;

    @MockBean
    private CustomerService mockCustomerService;

    @MockBean
    private ItemService mockItemService;

    @Test
    public void getRestaurantList_noAuth_returns200() throws Exception {
        when(mockRestaurantService.restaurantsByRating()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/restaurant"))
                .andExpect(status().isOk());
    }

    @Test
    public void getRestaurantByUuid_noAuth_returns200() throws Exception {
        StateEntity state = new StateEntity();
        state.setUuid(UUID.randomUUID().toString());
        state.setStateName("Maharashtra");

        AddressEntity address = new AddressEntity();
        address.setUuid(UUID.randomUUID().toString());
        address.setFlatBuilNo("10 Main St");
        address.setLocality("Downtown");
        address.setCity("Mumbai");
        address.setPincode("400001");
        address.setState(state);

        RestaurantEntity restaurant = new RestaurantEntity();
        restaurant.setUuid(UUID.randomUUID().toString());
        restaurant.setRestaurantName("Test");
        restaurant.setPhotoUrl("https://example.com/photo.jpg");
        restaurant.setCustomerRating(4.0);
        restaurant.setAvgPrice(200);
        restaurant.setNumberCustomersRated(10);
        restaurant.setAddress(address);
        when(mockRestaurantService.restaurantByUUID(anyString())).thenReturn(restaurant);
        when(mockCategoryService.getCategoriesByRestaurant(anyString())).thenReturn(Collections.emptyList());
        when(mockItemService.getItemsByCategoryAndRestaurant(anyString(), anyString())).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/restaurant/" + restaurant.getUuid()))
                .andExpect(status().isOk());
    }

    @Test
    public void searchRestaurantByName_noAuth_returns200() throws Exception {
        when(mockRestaurantService.restaurantsByName(anyString())).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/restaurant/name/pizza"))
                .andExpect(status().isOk());
    }

    @Test
    public void getAllCategories_noAuth_returns200() throws Exception {
        when(mockCategoryService.getAllCategoriesOrderedByName()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/category"))
                .andExpect(status().isOk());
    }

    @Test
    public void getRestaurantsByCategory_noAuth_returns200() throws Exception {
        CategoryEntity category = new CategoryEntity();
        category.setUuid(UUID.randomUUID().toString());
        category.setCategoryName("Italian");
        when(mockCategoryService.getCategoryById(anyString())).thenReturn(category);
        when(mockRestaurantService.restaurantByCategory(anyString())).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/restaurant/category/" + category.getUuid()))
                .andExpect(status().isOk());
    }
}
