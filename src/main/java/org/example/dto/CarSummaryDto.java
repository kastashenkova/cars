package org.example.dto;

public record CarSummaryDto(
        long totalCars,
        long carsWithElectricFuelType,
        long carsWithAutomaticTransmissionType,
        long availableCars
) {}
