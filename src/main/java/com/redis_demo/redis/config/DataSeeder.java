package com.redis_demo.redis.config;

import org.springframework.stereotype.Component;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.redis_demo.redis.repositories.ProductRepository;
import org.springframework.boot.CommandLineRunner;


import com.redis_demo.redis.entity.Product;

@Component
@RequiredArgsConstructor
@Slf4j

public class DataSeeder implements CommandLineRunner {
    
    private final ProductRepository productRepository;

    @Override
    public void run(String... args) {
        if(productRepository.count() == 0) {
            log.info("Seeding initial product data...");
            productRepository.save(new Product(null, "Product 1", "Description for Product 1", 10.0, 100, "Category A", null));
            productRepository.save(new Product(null, "Product 2", "Description for Product 2", 20.0, 200, "Category B", null));
            productRepository.save(new Product(null, "Product 3", "Description for Product 3", 30.0,    300, "Category A", null));  
            productRepository.save(new Product(null, "Product 4", "Description for Product 4", 40.0, 400, "Category C", null));
            productRepository.save(new Product(null, "Product 5", "Description for Product 5", 50.0, 500, "Category B", null));
            productRepository.save(new Product(null, "Product 6", "Description for Product 6", 60.0, 600, "Category C", null)); 
            productRepository.save(new Product(null, "Product 7", "Description for Product 7", 70.0, 700, "Category A", null));
            productRepository.save(new Product(null, "Product 8", "Description for Product 8", 80.0, 800, "Category B", null));
            productRepository.save(new Product(null, "Product 9", "Description for Product 9", 90.0, 900, "Category C", null));
            productRepository.save(new Product(null, "Product 10", "Description for Product 10", 100.0, 1000, "Category A", null));
        }
        log.info("Product data seeding completed.");
    }

}
