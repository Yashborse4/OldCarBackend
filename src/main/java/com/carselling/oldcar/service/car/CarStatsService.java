package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.CarStatistics;
import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.repository.CarRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Handles vehicle engagement counters and aggregate statistics.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CarStatsService {

    private final CarRepository carRepository;

    @Async
    public void trackVehicleView(String id) {
        log.debug("Tracking view for vehicle: {}", id);
        try {
            Long carId = CarValidationHelper.parseCarId(id);
            carRepository.incrementViewCount(carId);
        } catch (DataAccessException | BusinessException e) {
            log.warn("Failed to increment view count for car {}: {}", id, e.getMessage());
        }
    }

    public void trackVehicleInquiry(String id) {
        log.debug("Tracking inquiry for vehicle: {}", id);
        Car car = findCar(id);
        car.setInquiryCount(car.getInquiryCount() != null ? (long) car.getInquiryCount() + 1L : 1L);
        carRepository.save(car);
    }

    public void trackVehicleShare(String id, String platform) {
        log.debug("Tracking share for vehicle: {} on platform: {}", id, platform);
        Car car = findCar(id);
        car.incrementShareCount();
        carRepository.save(car);
    }

    @Transactional(readOnly = true)
    public CarStatistics getCarStatistics() {
        log.debug("Getting car statistics for admin dashboard");

        long totalCars = carRepository.count();
        long activeCars = carRepository.countByIsActive(true);
        long soldCars = carRepository.countByIsSold(true);
        long featuredCars = carRepository.countByIsFeaturedTrueAndFeaturedUntilAfter(LocalDateTime.now());
        long newCarsLast7Days = carRepository.countCarsCreatedSince(LocalDateTime.now().minusDays(7));

        return CarStatistics.builder()
                .totalCars(totalCars)
                .activeCars(activeCars)
                .soldCars(soldCars)
                .featuredCars(featuredCars)
                .inactiveCars(totalCars - activeCars)
                .newCarsLast7Days(newCarsLast7Days)
                .lastUpdated(LocalDateTime.now())
                .build();
    }

    public void incrementCarStat(String id, String statType) {
        Car car = findCar(id);
        switch (statType) {
            case "video_play" -> car.incrementVideoPlayCount();
            case "image_swipe" -> car.incrementImageSwipeCount();
            case "contact_click" -> car.incrementContactClickCount();
            case "share" -> car.incrementShareCount();
            case "view" -> car.incrementViewCount();
            default -> throw new IllegalArgumentException("Invalid stat type: " + statType);
        }
        carRepository.save(car);
    }

    private Car findCar(String id) {
        Long carId = CarValidationHelper.parseCarId(id);
        return carRepository.findById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Car", "id", id));
    }
}
