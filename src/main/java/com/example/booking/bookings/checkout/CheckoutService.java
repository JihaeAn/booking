package com.example.booking.bookings.checkout;

import com.example.booking.bookings.reservation.StockStore;
import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import com.example.booking.products.entity.Product;
import com.example.booking.products.repository.ProductRepository;
import com.example.booking.users.entity.User;
import com.example.booking.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final StockStore stockStore;

    /**
     * 주문서 진입 시 필요한 정보를 제공한다. 순수 조회만 수행하며 재고를 차감하지 않는다
     */
    @Transactional(readOnly = true)
    public CheckoutResponse getCheckout(Long productId, Long userId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        return new CheckoutResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getCheckInAt(),
                product.getCheckOutAt(),
                user.getPointBalance(),
                stockStore.getStock(productId));
    }
}