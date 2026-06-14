package com.example.booking.users.service;

import com.example.booking.global.exception.BusinessException;
import com.example.booking.global.exception.ErrorCode;
import com.example.booking.users.entity.User;
import com.example.booking.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 포인트를 차감/복구한다.
 */
@Service
@RequiredArgsConstructor
public class PointService {

    private final UserRepository userRepository;

    public void deduct(Long userId, int amount) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (user.getPointBalance() < amount) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_POINT);
        }
        user.decreasePoint(amount);
    }

    public void restore(Long userId, int amount) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        user.increasePoint(amount);
    }
}