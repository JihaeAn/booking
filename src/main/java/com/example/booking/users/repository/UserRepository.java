package com.example.booking.users.repository;

import com.example.booking.users.entity.User;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 포인트 차감/복구를 직렬화하기 위해 행 단위 비관적 락으로 조회한다.
     * 반드시 트랜잭션 내에서 호출해야 락이 커밋 시점까지 유지된다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(Long id);
}
