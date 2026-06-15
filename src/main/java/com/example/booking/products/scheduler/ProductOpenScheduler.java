package com.example.booking.products.scheduler;

import com.example.booking.bookings.reservation.StockStore;
import com.example.booking.products.entity.Product;
import com.example.booking.products.repository.ProductRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 오픈이 임박한 상품의 재고만 Redis에 미리 시드한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductOpenScheduler {

    private final ProductRepository productRepository;
    private final StockStore stockStore;

    @Value("${booking.stock.seed-lead-minutes:10}")
    private long seedLeadMinutes;

    /** 시드한 재고 키를 close_at 이후 더 유지할 시간 */
    @Value("${booking.stock.seed-ttl-after-close-hours:3}")
    private long seedTtlAfterCloseHours;

    @Scheduled(fixedDelayString = "${booking.stock.seed-interval-ms:60000}")
    public void seedOpeningSoon() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime scheduledTime = now.plusMinutes(seedLeadMinutes);
        List<Product> targets = productRepository.findSeedTargets(scheduledTime, now);
        for (Product product : targets) {
            Duration ttl = Duration.between(now, product.getCloseAt().plusHours(seedTtlAfterCloseHours));
            stockStore.seedIfAbsent(product.getId(), product.getTotalStock(), ttl);
        }
        if (!targets.isEmpty()) {
            log.debug("재고 시드 대상 {}건 처리", targets.size());
        }
    }
}