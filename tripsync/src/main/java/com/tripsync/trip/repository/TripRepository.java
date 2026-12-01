package com.tripsync.trip.repository;

import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.entity.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, Long> {

    default Optional<Trip> findActiveById(Long id) {
        return findById(id).filter(trip -> trip.getStatus() != TripStatus.DELETED);
    }

}
