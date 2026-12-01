package org.example.product.repository;

import org.example.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product,Long> {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
    update Product p
       set p.quantity = p.quantity + :amount,
           p.createdBy = :updatedBy,
           p.version = p.version + 1
     where p.id = :id
       and lower(p.name) = lower(:name)
       and p.quantity <= :maxQuantity - (case when :amount >= 0 then :amount else 0 end)
       and :amount >= 0
    """)
    int addQuantity(@Param("id") Long id,
                    @Param("name") String name,
                    @Param("amount") int amount,
                    @Param("updatedBy") String updatedBy,
                    @Param("maxQuantity") long maxQuantity);
}
