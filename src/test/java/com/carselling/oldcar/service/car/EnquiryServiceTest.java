package com.carselling.oldcar.service.car;

import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.Enquiry;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.CarRepository;
import com.carselling.oldcar.repository.EnquiryRepository;
import com.carselling.oldcar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnquiryServiceTest {

    @Mock
    private EnquiryRepository enquiryRepository;
    @Mock
    private CarRepository carRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private EnquiryService enquiryService;

    @Test
    void createEnquiry_savesWithNewStatus() {
        User user = new User();
        user.setId(1L);
        Car car = Car.builder().id(10L).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(carRepository.findById(10L)).thenReturn(Optional.of(car));
        when(enquiryRepository.save(any(Enquiry.class))).thenAnswer(i -> i.getArgument(0));

        Enquiry created = enquiryService.createEnquiry(
                1L, 10L, Enquiry.EnquiryType.TEST_DRIVE_REQUEST, "Tomorrow?", "Morning",
                LocalDateTime.now().plusDays(1), "9999999999");

        assertEquals(Enquiry.EnquiryStatus.NEW, created.getStatus());
        assertEquals(Enquiry.EnquiryType.TEST_DRIVE_REQUEST, created.getType());
        assertEquals(car, created.getCar());
    }

    @Test
    void createEnquiry_throwsWhenUserMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> enquiryService.createEnquiry(
                99L, 10L, Enquiry.EnquiryType.CALLBACK_REQUEST, "msg", null, null, null));
    }

    @Test
    void updateEnquiryStatus_updatesAndSaves() {
        Enquiry enquiry = Enquiry.builder().id(7L).status(Enquiry.EnquiryStatus.NEW).build();
        when(enquiryRepository.findById(7L)).thenReturn(Optional.of(enquiry));
        when(enquiryRepository.save(any(Enquiry.class))).thenAnswer(i -> i.getArgument(0));

        Enquiry updated = enquiryService.updateEnquiryStatus(7L, Enquiry.EnquiryStatus.CONTACTED);
        assertEquals(Enquiry.EnquiryStatus.CONTACTED, updated.getStatus());
    }
}
