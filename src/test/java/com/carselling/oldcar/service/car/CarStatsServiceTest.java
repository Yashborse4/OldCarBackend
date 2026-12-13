package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.CarStatistics;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.repository.CarRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarStatsServiceTest {

    @Mock
    private CarRepository carRepository;

    @InjectMocks
    private CarStatsService carStatsService;

    @Test
    void getCarStatistics_computesInactiveCount() {
        when(carRepository.count()).thenReturn(20L);
        when(carRepository.countByIsActive(true)).thenReturn(14L);
        when(carRepository.countByIsSold(true)).thenReturn(3L);
        when(carRepository.countByIsFeaturedTrueAndFeaturedUntilAfter(any())).thenReturn(2L);
        when(carRepository.countCarsCreatedSince(any())).thenReturn(5L);

        CarStatistics stats = carStatsService.getCarStatistics();
        assertEquals(20L, stats.getTotalCars());
        assertEquals(14L, stats.getActiveCars());
        assertEquals(6L, stats.getInactiveCars());
        assertEquals(3L, stats.getSoldCars());
        assertEquals(2L, stats.getFeaturedCars());
        assertEquals(5L, stats.getNewCarsLast7Days());
    }

    @Test
    void incrementCarStat_rejectsUnknownStatAndIncrementsValid() {
        Car car = Car.builder().id(10L).viewCount(0L).shareCount(0L).build();
        when(carRepository.findById(10L)).thenReturn(Optional.of(car));

        carStatsService.incrementCarStat("10", "share");
        assertEquals(1L, car.getShareCount());
        verify(carRepository).save(car);

        assertThrows(IllegalArgumentException.class, () -> carStatsService.incrementCarStat("10", "bogus"));
    }

    @Test
    void trackVehicleInquiry_throwsWhenMissing() {
        when(carRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> carStatsService.trackVehicleInquiry("99"));
    }

    @Test
    void trackVehicleView_delegatesToRepository() {
        carStatsService.trackVehicleView("10");
        verify(carRepository).incrementViewCount(10L);
    }
}
