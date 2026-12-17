package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.api.model.CategoriesListResponse;
import com.upgrad.FoodOrderingApp.api.model.CategoryDetailsResponse;
import com.upgrad.FoodOrderingApp.api.model.CategoryListResponse;
import com.upgrad.FoodOrderingApp.api.model.ItemList;
import com.upgrad.FoodOrderingApp.service.business.CategoryService;
import com.upgrad.FoodOrderingApp.service.entity.CategoryEntity;
import com.upgrad.FoodOrderingApp.service.exception.CategoryNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    /**
     * Method takes categoryId from customer, returns category from database
     *
     * @param categoryId category id as request path var
     * @return ResponseEntity with Category details
     * @throws CategoryNotFoundException on invalid category id
     */
    @CrossOrigin
    @RequestMapping(method = RequestMethod.GET, path = "/category/{category_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CategoryDetailsResponse> getCategoryById(
        @PathVariable("category_id") final String categoryId) throws CategoryNotFoundException {

        // Retrieve category from database
        CategoryEntity categoryEntity = categoryService.getCategoryById(categoryId);

        ArrayList<ItemList> itemList = new ArrayList<>();

        // Map retrieved item Entity to Item Object List
        categoryEntity.getItems().forEach(items ->
            itemList.add(
                new ItemList()
                    .id(UUID.fromString(items.getUuid()))
                    .itemName(items.getItemName())
                    .itemType(ItemList.ItemTypeEnum.fromValue(items.getType().getValue()))
                    .price(items.getPrice())
            ));

        // Map retrieved Category Entity to Response Object List
        CategoryDetailsResponse categoryDetailsResponse = new CategoryDetailsResponse()
            .categoryName(categoryEntity.getCategoryName())
            .id(UUID.fromString(categoryEntity.getUuid()))
            .itemList(itemList);

        return new ResponseEntity<CategoryDetailsResponse>(categoryDetailsResponse, HttpStatus.OK);
    }

    /**
     * Method takes input from customer, returns all categories
     *
     * @return ResponseEntity with list of Categories
     */
    @CrossOrigin
    @RequestMapping(method = RequestMethod.GET, path = "/category", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CategoriesListResponse> getAllCategoriesOrderedByName() {

        // Retrieve categories list from database
        List<CategoryEntity> categoryEntityList = categoryService.getAllCategoriesOrderedByName();

        CategoriesListResponse categoriesListResponse = new CategoriesListResponse();

        // Map retrieved Category Entity to Response Object List
        categoryEntityList.forEach(category ->
                categoriesListResponse.addCategoriesItem(
                        new CategoryListResponse()
                                .id(UUID.fromString(category.getUuid()))
                                .categoryName(category.getCategoryName())
                ));

        return new ResponseEntity<CategoriesListResponse>(categoriesListResponse, HttpStatus.OK);
    }

    /**
     * GET /categories — public endpoint returning all cuisine categories (id, name).
     */
    @CrossOrigin
    @RequestMapping(method = RequestMethod.GET, path = "/categories", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getAllCategories() {
        List<CategoryEntity> categories = categoryService.getAllCategoriesOrderedByName();

        List<Map<String, Object>> categoryList = new ArrayList<>();
        if (categories != null) {
            for (CategoryEntity cat : categories) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", cat.getUuid());
                item.put("name", cat.getCategoryName());
                categoryList.add(item);
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("categories", categoryList);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

}
