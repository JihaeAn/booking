package com.example.booking.accommodations.repository;

import com.example.booking.accommodations.entity.Accommodation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccommodationRepository extends JpaRepository<Accommodation, Long> {
}