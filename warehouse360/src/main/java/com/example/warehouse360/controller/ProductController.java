package com.example.warehouse360.controller;

import com.example.warehouse360.dto.ProductDTO;
import com.example.warehouse360.entity.Product;
import com.example.warehouse360.enums.*;
import com.example.warehouse360.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    // 1. Create product
    // POST http://localhost:8082/api/products
    @PostMapping
    public ResponseEntity<Product> createProduct(
            @Valid @RequestBody ProductDTO dto) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.createProduct(dto));
    }

    // 2. Get all products
    // GET http://localhost:8082/api/products
    @GetMapping
    public List<Product> getAllProducts() {

        return productService.getAllProducts();
    }

    // 3. Get product by ID
    // GET http://localhost:8082/api/products/1
    @GetMapping("/{id}")
    public Product getProductById(@PathVariable Long id) {

        return productService.getProductById(id);
    }

    // 4. Get product by SKU
    // GET http://localhost:8082/api/products/sku/SKU-001
    @GetMapping("/sku/{sku}")
    public Product getProductBySku(@PathVariable String sku) {

        return productService.getProductBySku(sku);
    }

    // 5. Update product
    // PUT http://localhost:8082/api/products/1
    @PutMapping("/{id}")
    public Product updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductDTO dto) {

        return productService.updateProduct(id, dto);
    }

    // 6. Delete product
    // DELETE http://localhost:8082/api/products/1
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteProduct(
            @PathVariable Long id) {

        productService.deleteProduct(id);

        return ResponseEntity.ok(
                "Product deleted successfully!");
    }

    // 7. Search products
    // GET http://localhost:8082/api/products/search?name=laptop
    @GetMapping("/search")
    public List<Product> searchProducts(
            @RequestParam String name) {

        return productService.searchProducts(name);
    }

    // 8. Filter by category
    // GET http://localhost:8082/api/products/category/ELECTRONICS
    @GetMapping("/category/{category}")
    public List<Product> getProductsByCategory(
            @PathVariable ProductCategory category) {

        return productService.getProductsByCategory(category);
    }

    // 9. Filter by status
    // GET http://localhost:8082/api/products/status/ACTIVE
    @GetMapping("/status/{status}")
    public List<Product> getProductsByStatus(
            @PathVariable ProductStatus status) {

        return productService.getProductsByStatus(status);
    }
}