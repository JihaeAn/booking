package com.example.booking.products.service;

import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import com.example.booking.products.entity.Product;
import com.example.booking.products.repository.ProductRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductReader {

    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public Product getById(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    /** 예약 가능한 상품만 반환한다. */
    @Transactional(readOnly = true)
    public Product getOpenProduct(Long productId) {
        Product product = getById(productId);
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(product.getOpenAt()) || !now.isBefore(product.getCloseAt())) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_OPEN);
        }
        return product;
    }
}