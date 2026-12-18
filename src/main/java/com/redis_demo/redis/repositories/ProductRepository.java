package com.redis_demo.redis.repositories;

import org.springframework.stereotype.Repository;
import com.redis_demo.redis.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByCategory(String category);
}
