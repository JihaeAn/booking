package com.example.booking.bookings.checkout;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final CheckoutService checkoutService;

    /**
     * 주문서 진입 API
     */
    @GetMapping("/{productId}")
    public CheckoutResponse checkout(@PathVariable Long productId, @RequestParam Long userId) {
        return checkoutService.getCheckout(productId, userId);
    }
}