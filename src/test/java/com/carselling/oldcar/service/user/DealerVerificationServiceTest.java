package com.carselling.oldcar.service.user;

import com.carselling.oldcar.dto.dealer.DealerVerificationRequestDto;
import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.exception.InsufficientPermissionException;
import com.carselling.oldcar.exception.UnauthorizedActionException;
import com.carselling.oldcar.model.DealerStatus;
import com.carselling.oldcar.model.DealerVerificationRequest.VerificationStatus;
import com.carselling.oldcar.model.Role;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.DealerVerificationRepository;
import com.carselling.oldcar.repository.UserRepository;
import com.carselling.oldcar.service.auth.AuthService;
import com.carselling.oldcar.service.car.CarService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DealerVerificationServiceTest {

    @Mock
    private DealerVerificationRepository verificationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthService authService;
    @Mock
    private CarService carService;

    @InjectMocks
    private DealerVerificationService verificationService;

    @Test
    void submitVerificationRequest_rejectsDifferentNonAdminUser() {
        User other = new User();
        other.setId(2L);
        other.setRole(Role.DEALER);
        when(authService.getCurrentUser()).thenReturn(other);

        assertThrows(InsufficientPermissionException.class,
                () -> verificationService.submitVerificationRequest(1L, new DealerVerificationRequestDto()));
    }

    @Test
    void submitVerificationRequest_rejectsNonDealerRole() {
        User user = new User();
        user.setId(1L);
        user.setRole(Role.USER);
        when(authService.getCurrentUser()).thenReturn(user);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(UnauthorizedActionException.class,
                () -> verificationService.submitVerificationRequest(1L, new DealerVerificationRequestDto()));
    }

    @Test
    void submitVerificationRequest_rejectsAlreadyVerifiedOrPending() {
        User dealer = new User();
        dealer.setId(1L);
        dealer.setRole(Role.DEALER);
        dealer.setDealerStatus(DealerStatus.VERIFIED);
        when(authService.getCurrentUser()).thenReturn(dealer);
        when(userRepository.findById(1L)).thenReturn(Optional.of(dealer));

        assertThrows(BusinessException.class,
                () -> verificationService.submitVerificationRequest(1L, new DealerVerificationRequestDto()));

        dealer.setDealerStatus(DealerStatus.UNVERIFIED);
        when(verificationRepository.existsByDealerIdAndStatus(1L, VerificationStatus.PENDING)).thenReturn(true);
        assertThrows(BusinessException.class,
                () -> verificationService.submitVerificationRequest(1L, new DealerVerificationRequestDto()));
    }
}
