package com.example.warehouse360.service;

import com.example.warehouse360.dto.ProductDTO;
import com.example.warehouse360.entity.Product;
import com.example.warehouse360.enums.*;
import com.example.warehouse360.repository.InventoryRepository;
import com.example.warehouse360.repository.ProductRepository;
import com.example.warehouse360.exception.*;
import com.example.warehouse360.repository.StockTransferRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final StockTransferRepository transferRepository;

    public ProductService(
        ProductRepository productRepository,
        InventoryRepository inventoryRepository,
        StockTransferRepository transferRepository) {

       this.productRepository = productRepository;
       this.inventoryRepository = inventoryRepository;
       this.transferRepository = transferRepository;
    }

    // Create product
    @Transactional
    public Product createProduct(ProductDTO dto) {

        String sku = normalizeSku(dto.getSku());

        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new DuplicateResourceException(
                    "Product SKU already exists");
        }

        Product product = new Product();

        mapProduct(dto, product);

        return productRepository.save(product);
    }

    // Get all products
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // Get product by ID
    public Product getProductById(Long id) {

        return productRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with ID: " + id));
    }

    // Get product by SKU
    public Product getProductBySku(String sku) {

        return productRepository
                .findBySkuIgnoreCase(normalizeSku(sku))
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found with SKU: " + sku));
    }

    // Update product
    @Transactional
    public Product updateProduct(Long id, ProductDTO dto) {

        Product product = getProductById(id);

        String sku = normalizeSku(dto.getSku());

        if (!product.getSku().equalsIgnoreCase(sku)
                && productRepository.existsBySkuIgnoreCase(sku)) {

            throw new DuplicateResourceException(
                    "Product SKU already exists");
        }

        mapProduct(dto, product);

        return productRepository.save(product);
    }

    // Delete product
    @Transactional
    public void deleteProduct(Long id) {

        Product product = getProductById(id);

        if (inventoryRepository.existsByProductId(id)) {

            throw new InvalidOperationException(
                    "Cannot delete product with inventory records");
        }

        if (transferRepository.existsByProductId(id)) {

            throw new InvalidOperationException(
                    "Cannot delete product with transfer history");
        }

        productRepository.delete(product);
    }

    // Search by product name
    public List<Product> searchProducts(String name) {

        return productRepository
                .findByNameContainingIgnoreCase(name);
    }

    // Filter by category
    public List<Product> getProductsByCategory(
            ProductCategory category) {

        return productRepository.findByCategory(category);
    }

    // Filter by status
    public List<Product> getProductsByStatus(
            ProductStatus status) {

        return productRepository.findByStatus(status);
    }

    // Convert DTO to Entity
    private void mapProduct(ProductDTO dto, Product product) {

        product.setSku(normalizeSku(dto.getSku()));
        product.setName(dto.getName().trim());
        product.setDescription(dto.getDescription());
        product.setCategory(dto.getCategory());
        product.setUnitPrice(dto.getUnitPrice());
        product.setUnitOfMeasure(dto.getUnitOfMeasure().trim());

        if (dto.getStatus() != null) {
            product.setStatus(dto.getStatus());
        }
    }

    // Standardize SKU format
    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }
}