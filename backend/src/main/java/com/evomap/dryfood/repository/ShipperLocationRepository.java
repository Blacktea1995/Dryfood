package com.evomap.dryfood.repository;

import com.evomap.dryfood.model.ShipperLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShipperLocationRepository extends JpaRepository<ShipperLocation, Long> {

    Optional<ShipperLocation> findByOrderId(Long orderId);
}
