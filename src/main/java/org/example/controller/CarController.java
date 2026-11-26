package org.example.controller;

import java.math.BigDecimal;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.example.dto.CarRequestDto;
import org.example.dto.CarResponseDto;
import org.example.dto.UpdateCarStatusRequestDto;
import org.example.dto.ai.AIAnalysisResponseDto;
import org.example.dto.ai.AIQuestionRequest;
import org.example.service.CarService;
import org.example.validation.OnCreate;
import org.example.validation.OnUpdate;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CarController {

    private final CarService carService;

    public CarController(CarService carService) {
        this.carService = carService;
    }

    @PostMapping("/ai/analyze")
    @Operation(summary = "Ask the car retailer assistant")
    public AIAnalysisResponseDto askAssistant(@Valid @RequestBody AIQuestionRequest request) {
        return carService.inspectMarket(request.question());
    }

    @GetMapping("/cars/rental-fee-other-currency/{id}")
    public BigDecimal calculatePrice(@PathVariable String id,
                                     @RequestParam String currency) {
        return carService.calculateRentalSurchargeInInternationalCurrency(id, currency);
    }

    @PostMapping("/cars")
    @ResponseStatus(HttpStatus.CREATED)
    public CarResponseDto createCar(
            @Validated(OnCreate.class)
            @RequestBody CarRequestDto request) {
        return carService.createCar(request);
    }

    @GetMapping("/cars/{id}")
    public CarResponseDto getCarById(@PathVariable String id) {
        return carService.getCar(id);
    }

    @GetMapping("/cars")
    public List<CarResponseDto> getCars() {
        return carService.getCars();
    }

    @PutMapping("/cars/{id}/status")
    public CarResponseDto updateCarStatus(
            @PathVariable String id,
            @Validated(OnUpdate.class)
            @RequestBody UpdateCarStatusRequestDto statusRequestDto) {
        return carService.updateCarStatus(id, statusRequestDto);
    }

    @DeleteMapping("/cars/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCar(@PathVariable String id) {
        carService.deleteCar(id);
    }
}
