package com.example.booking.products.repository;

import com.example.booking.products.entity.Product;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * 재고 시드 대상:
     * 오픈이 임박했고(open_at <= scheduledTime) 아직 마감되지 않은(close_at > now) 상품
     */
    @Query("select p from Product p where p.openAt <= :scheduledTime and p.closeAt > :now")
    List<Product> findSeedTargets(@Param("scheduledTime") LocalDateTime scheduledTime,
                                  @Param("now") LocalDateTime now);
}