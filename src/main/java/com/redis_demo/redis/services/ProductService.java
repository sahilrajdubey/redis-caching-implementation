package com.redis_demo.redis.services;

import org.springframework.stereotype.Service;
import com.redis_demo.redis.repositories.ProductRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.redis_demo.redis.entity.Product;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import java.util.List;


@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;

    public ResponseEntity<List<Product>> getAllProducts() {
        log.info("Fetching all products from the database");
        slowDbCall(); 
        List<Product> products = productRepository.findAll();
        return ResponseEntity.ok(products);
    }

@Cacheable(value = "products", key = "#id")
public Product getProductById(Long id) {

    log.info("Fetching product with ID: {}", id);
    slowDbCall();
    Product product = productRepository.findById(id).orElse(null);

    log.info("Product fetched from DB: {}", product);

    return product;
}

    public Product createProduct(Product product) {
        log.info("Creating a new product: {}", product);
        slowDbCall();
        return productRepository.save(product);
    }
    
    @CachePut(value = "products", key = "#id")
    public Product updateProduct(Long id, Product product) {
        log.info("Updating product with ID: {}", id);
        slowDbCall();
        Product existingProduct = productRepository.findById(id).orElse(null);
        if (existingProduct == null) {
            return null;
        }
        existingProduct.setName(product.getName());
        existingProduct.setDescription(product.getDescription());
        existingProduct.setPrice(product.getPrice());
        existingProduct.setStock(product.getStock());
        existingProduct.setCategory(product.getCategory());
        return productRepository.save(existingProduct);
    }
    
    @CacheEvict(value = "products", key = "#id")
    public void deleteProduct(Long id) {
        log.info("Deleting product with ID: {}", id);
        slowDbCall();
        productRepository.deleteById(id);
    }
    
    private void slowDbCall() {
        try {
            Thread.sleep(500); //artificial delay to simulate a slow database call
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

}
