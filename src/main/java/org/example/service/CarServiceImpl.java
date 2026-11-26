package org.example.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.example.aspect.AuditAction;
import org.example.dto.CarRequestDto;
import org.example.dto.CarResponseDto;
import org.example.dto.CarSummaryDto;
import org.example.dto.UpdateCarStatusRequestDto;
import org.example.dto.ai.AIAnalysisResponseDto;
import org.example.entity.CarEntity;
import org.example.entity.enums.CarStatus;
import org.example.exception.CarNotFoundException;
import org.example.exception.DuplicateCarException;
import org.example.exception.InvalidCarStateException;
import org.example.exception.InvalidCurrencyException;
import org.example.repository.CarRepository;
import org.example.service.fuel_strategy.FuelStrategy;
import org.example.service.transmission_strategy.TransmissionStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CarServiceImpl implements CarService {
    private static final Logger log = LoggerFactory.getLogger(CarServiceImpl.class);

    private final CarRepository carRepository;
    private final Map<String, FuelStrategy> fuelStrategyMap;
    private final Map<String, TransmissionStrategy> transmissionStrategyMap;
    private final Map<String, Function<BigDecimal, BigDecimal>> converters;

    private final ChatClient chatClient;

    public CarServiceImpl(CarRepository carRepository,
                          List <FuelStrategy> fuelStrategyList,
                          List <TransmissionStrategy> transmissionStrategyList,
                          Map<String, Function<BigDecimal, BigDecimal>> converters,
                          ChatClient chatClient) {
        this.carRepository = carRepository;
        this.fuelStrategyMap = fuelStrategyList.stream()
                .collect(Collectors.toMap(
                        s -> s.getFuelType().toString(),
                        Function.identity()
                ));
        this.transmissionStrategyMap = transmissionStrategyList.stream()
                .collect(Collectors.toMap(
                        s -> s.getTransmission().toString(),
                        Function.identity()
                ));
        this.converters = converters;
        this.chatClient = chatClient;
    }

    @Override
    public AIAnalysisResponseDto inspectMarket(String question) {
        try {
            AIAnalysisResponseDto res = chatClient.prompt()
                    .user(userSpec -> userSpec
                            .text("Analyze the following car deal or pricing inquiry: {question}")
                            .param("question", question))
                    .call()
                    .entity(AIAnalysisResponseDto.class);

            return res != null ? res : analysisFallback();

        } catch (Exception ex) {
            return analysisFallback();
        }
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "car_summaries", key = "'global'", sync = true)
    public CarSummaryDto getSummary() {
        log.info("Calculation of aggregated analytical metrics for a car system from a database");

        long total = carRepository.count();
        long carsWithElectricFuelType = carRepository.countCarsWithElectricFuelType();
        long carsWithAutomaticTransmissionType = carRepository.countCarsWithAutomaticTransmissionType();
        long availableCars = carRepository.countAvailableCars();

        return new CarSummaryDto(total,
                carsWithElectricFuelType,
                carsWithAutomaticTransmissionType,
                availableCars);
    }

    @Override
    @AuditAction(action = "RENTAL_SURCHARGE_IN_CURRENCY")
    public BigDecimal calculateRentalSurchargeInInternationalCurrency(String carId, String currency) {
        CarEntity car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car does not exist with id: " + carId));

        Function<BigDecimal, BigDecimal> converter = converters.get(currency.toUpperCase());
        if (converter == null) {
            throw new InvalidCurrencyException("Unsupported currency: " + currency);
        }
        return converter.apply(car.getRentalSurcharge()).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional
    @AuditAction(action = "CREATE_CAR", logParameters = false)
    @CacheEvict(value = "car_summaries", allEntries = true)
    public CarResponseDto createCar(CarRequestDto carRequestDto) {
        String id = (carRequestDto.carId() != null && !carRequestDto.carId().isBlank())
                ? carRequestDto.carId()
                : UUID.randomUUID().toString();

        if (carRepository.existsById(id)) {
            throw new DuplicateCarException(
                    "Car with ID '" + id + "' already exists");
        }

        if (carRepository.existsByVehicleIdentificationNumber((
                carRequestDto.vehicleIdentificationNumber()))) {
            throw new DuplicateCarException(
                    "Car with vehicle identification number '"
                            + carRequestDto.vehicleIdentificationNumber() + "' already exists");
        }

        if (carRepository.existsByLicensePlate((
                carRequestDto.licensePlate()))) {
            throw new DuplicateCarException(
                    "Car with license plate '"
                            + carRequestDto.licensePlate() + "' already exists");
        }

        String fuelType = carRequestDto.fuelType().toString();
        FuelStrategy fuelStrategy = fuelStrategyMap.get(fuelType);
        if (fuelStrategy == null) {
            throw new InvalidCarStateException(
                    "Unsupported fuel type: " + carRequestDto.fuelType());
        }

        String transmission = carRequestDto.transmission().toString();
        TransmissionStrategy transmissionStrategy = transmissionStrategyMap.get(transmission);
        if (transmissionStrategy == null) {
            throw new InvalidCarStateException(
                    "Unsupported transmission type: " + carRequestDto.transmission());
        }

        BigDecimal targetBaseFee = fuelStrategy.calculateBaseFee(carRequestDto.carYear());
        BigDecimal targetRentalSurcharge = transmissionStrategy
                .calculateRentalSurcharge(targetBaseFee);

        CarEntity newCar = new CarEntity();
        newCar.setCarId(id)
                .setOwnerEmail(carRequestDto.ownerEmail())
                .setVehicleIdentificationNumber(carRequestDto.vehicleIdentificationNumber())
                .setLicensePlate(carRequestDto.licensePlate())
                .setModel(carRequestDto.model())
                .setColor(carRequestDto.color())
                .setCarYear(carRequestDto.carYear())
                .setFuelType(carRequestDto.fuelType())
                .setTransmission(carRequestDto.transmission())
                .setBaseFee(targetBaseFee)
                .setRentalSurcharge(targetRentalSurcharge)
                .setCarStatus(CarStatus.AVAILABLE);

        CarEntity savedCar = carRepository.save(newCar);

        return mapToResponse(savedCar);
    }

    @Override
    @AuditAction(action = "GET_CAR")
    @Cacheable(value = "cars", key = "#id")
    public CarResponseDto getCar(String id) {
        CarEntity car = carRepository.findById(id)
                .orElseThrow(() -> new CarNotFoundException("Car does not exist with id: " + id));

        log.info("Found car: {}", car);

        return mapToResponse(car);
    }

    @Override
    @AuditAction(action = "GET_CARS")
    public List<CarResponseDto> getCars() {
        List<CarEntity> cars = new ArrayList<>(carRepository.findAll());

        log.info("All cars: {}", cars);

        return cars.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    @Override
    @AuditAction(action = "UPDATE_STATUS", logParameters = false)
    @Caching(
            put = @CachePut(value = "cars", key = "#result.carId()"),
            evict = @CacheEvict(value = "car_summaries", allEntries = true)
    )
    public CarResponseDto updateCarStatus(String id, UpdateCarStatusRequestDto statusRequestDto) {
        CarEntity car = carRepository.findById(id)
                .orElseThrow(() ->
                        new CarNotFoundException(
                                "Car with id " + id + " not found"
                        ));

        CarStatus currentStatus = car.getCarStatus();
        CarStatus newStatus = statusRequestDto.carStatus();

        if (newStatus == null
                || !currentStatus.canTransitionTo(newStatus)) {
            throw new InvalidCarStateException(
                    "Illegal state transition for car " + id
                            + " from " + currentStatus
                            + " to " + newStatus
            );
        }

        car.setCarStatus(newStatus);

        return mapToResponse(car);
    }

    @Override
    @Transactional
    @AuditAction(action = "DELETE_CAR", logParameters = false)
    @Caching(evict = {
            @CacheEvict(value = "cars", key = "#id"),
            @CacheEvict(value = "car_summaries", allEntries = true)
    })
    public void deleteCar(String id) {
        carRepository.findById(id)
                .orElseThrow(
                        () -> new CarNotFoundException("Car with id " + id + " not found"));
        carRepository.deleteById(id);
    }

    private CarResponseDto mapToResponse(CarEntity entity) {
        return new CarResponseDto(
                entity.getCarId(),
                entity.getOwnerEmail(),
                entity.getVehicleIdentificationNumber(),
                entity.getModel(),
                entity.getColor(),
                entity.getCarYear(),
                entity.getLicensePlate(),
                entity.getFuelType(),
                entity.getTransmission(),
                entity.getBaseFee(),
                entity.getRentalSurcharge(),
                entity.getCarStatus()
        );
    }

    private AIAnalysisResponseDto analysisFallback() {
        return new AIAnalysisResponseDto(
                "UNAVAILABLE",
                "UNKNOWN",
                "MANUAL_REVIEW",
                "AI analysis service is temporarily unavailable. Please, evaluate the deal manually!"
        );
    }
}
