package org.example.repository;

import org.example.entity.CarEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CarRepository extends JpaRepository<CarEntity, String> {
    boolean existsByVehicleIdentificationNumber(String vehicleIdentificationNumber);

    boolean existsByLicensePlate(String licensePlate);

    @Query("SELECT COUNT(c) FROM CarEntity c WHERE c.transmission = 'AUTOMATIC'")
    long countCarsWithAutomaticTransmissionType();

    @Query("SELECT COUNT(c) FROM CarEntity c WHERE c.fuelType = 'ELECTRIC'")
    long countCarsWithElectricFuelType();

    @Query("SELECT COUNT(c) FROM CarEntity c WHERE c.carStatus = 'AVAILABLE'")
    long countAvailableCars();
}
