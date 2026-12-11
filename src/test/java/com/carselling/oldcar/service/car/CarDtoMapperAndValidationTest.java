package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.car.CarRequest;
import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.CarStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CarDtoMapperAndValidationTest {

    @Test
    void resolveCarStatus_mapsAllFlags() {
        Car sold = Car.builder().isSold(true).isActive(true).isAvailable(false).build();
        assertEquals("Sold", CarDtoMapper.resolveCarStatus(sold));

        Car reserved = Car.builder().isSold(false).isActive(true).isAvailable(false).build();
        assertEquals("Reserved", CarDtoMapper.resolveCarStatus(reserved));

        Car available = Car.builder().isSold(false).isActive(true).isAvailable(true).build();
        assertEquals("Available", CarDtoMapper.resolveCarStatus(available));

        Car processing = Car.builder().isSold(false).isActive(false).isAvailable(false).build();
        assertEquals("Processing", CarDtoMapper.resolveCarStatus(processing));
    }

    @Test
    void validationHelper_rejectsInvalidIdsTransitionsAndLimits() {
        assertThrows(BusinessException.class, () -> CarValidationHelper.parseCarId("abc"));
        assertEquals(123L, CarValidationHelper.parseCarId(" 123 "));

        CarRequest badYear = CarRequest.builder().make("Honda").model("City").year(1800).build();
        assertThrows(BusinessException.class, () -> CarValidationHelper.validateCarRequest(badYear));

        assertThrows(BusinessException.class,
                () -> CarValidationHelper.validateStatusTransition(CarStatus.DELETED, CarStatus.PUBLISHED));
        assertThrows(BusinessException.class,
                () -> CarValidationHelper.validateMediaLimits(1, 0, true, 0));
        assertThrows(BusinessException.class,
                () -> CarValidationHelper.validateMediaLimits(0, 3, false, 7));
    }
}
