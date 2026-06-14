package com.example.booking.roomtypes.repository;

import com.example.booking.roomtypes.entity.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {

}