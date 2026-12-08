package org.example.product.repository;

import org.example.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product,Long> {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    UPDATE Product p
       SET p.quantity = p.quantity + :amount,
           p.createdBy = :updatedBy,
           p.version = p.version + 1
     WHERE p.id = :id
       AND LOWER(p.name) = LOWER(:name)
       AND p.quantity <= :maxQuantity - (CASE WHEN :amount >= 0 THEN :amount ELSE 0 END)
       AND :amount >= 0
    """)
    int addQuantity(@Param("id") Long id,
                    @Param("name") String name,
                    @Param("amount") int amount,
                    @Param("updatedBy") String updatedBy,
                    @Param("maxQuantity") long maxQuantity);
}
