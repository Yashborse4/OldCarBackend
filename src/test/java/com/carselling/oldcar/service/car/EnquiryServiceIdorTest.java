package com.carselling.oldcar.service.car;

import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.Enquiry;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.CarRepository;
import com.carselling.oldcar.repository.EnquiryRepository;
import com.carselling.oldcar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class EnquiryServiceIdorTest {

    @Test
    void dealerCannotUpdateEnquiryForAnotherDealersCar() {
        EnquiryRepository enquiryRepo = Mockito.mock(EnquiryRepository.class);
        CarRepository carRepo = Mockito.mock(CarRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);
        EnquiryService service = new EnquiryService(enquiryRepo, carRepo, userRepo);

        User owner = User.builder().id(10L).build();
        Car car = Car.builder().id(100L).owner(owner).build();
        Enquiry enquiry = Enquiry.builder().id(1L).car(car).status(Enquiry.EnquiryStatus.NEW).build();

        when(enquiryRepo.findById(1L)).thenReturn(Optional.of(enquiry));

        assertThrows(AccessDeniedException.class,
                () -> service.updateEnquiryStatus(1L, Enquiry.EnquiryStatus.CONTACTED, 99L, false));
    }

    @Test
    void ownerDealerAndAdminCanUpdateEnquiryStatus() {
        EnquiryRepository enquiryRepo = Mockito.mock(EnquiryRepository.class);
        CarRepository carRepo = Mockito.mock(CarRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);
        EnquiryService service = new EnquiryService(enquiryRepo, carRepo, userRepo);

        User owner = User.builder().id(10L).build();
        Car car = Car.builder().id(100L).owner(owner).build();
        Enquiry enquiry = Enquiry.builder().id(1L).car(car).status(Enquiry.EnquiryStatus.NEW).build();

        when(enquiryRepo.findById(1L)).thenReturn(Optional.of(enquiry));
        when(enquiryRepo.save(any(Enquiry.class))).thenAnswer(inv -> inv.getArgument(0));

        Enquiry updatedByOwner = service.updateEnquiryStatus(1L, Enquiry.EnquiryStatus.CONTACTED, 10L, false);
        assertEquals(Enquiry.EnquiryStatus.CONTACTED, updatedByOwner.getStatus());

        Enquiry updatedByAdmin = service.updateEnquiryStatus(1L, Enquiry.EnquiryStatus.LOST, 999L, true);
        assertEquals(Enquiry.EnquiryStatus.LOST, updatedByAdmin.getStatus());
    }
}
