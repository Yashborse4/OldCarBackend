package com.carselling.oldcar.service.user;

import com.carselling.oldcar.dto.car.CarResponse;
import com.carselling.oldcar.mapper.CarMapper;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.service.auth.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WishlistServiceTest {

    @Mock
    private CarMapper carMapper;
    @Mock
    private AuthService authService;
    @Mock
    private AsyncWishlistWorker asyncWishlistWorker;

    @InjectMocks
    private WishlistService wishlistService;

    @Test
    void toggleWishlist_dispatchesAsyncWorker() {
        User user = new User();
        user.setId(5L);
        user.setFavoriteCars(new HashSet<>());
        when(authService.getCurrentUser()).thenReturn(user);

        boolean added = wishlistService.toggleWishlist(42L);
        assertTrue(added);
        verify(asyncWishlistWorker).processWishlistToggle(5L, 42L, true);
    }

    @Test
    void getWishlist_returnsEmptyPageWhenOffsetOutOfBounds() {
        Car car = Car.builder().id(1L).build();
        User user = new User();
        user.setFavoriteCars(Set.of(car));
        when(authService.getCurrentUser()).thenReturn(user);
        when(carMapper.toResponse(car)).thenReturn(CarResponse.builder().id("1").build());

        Page<CarResponse> page = wishlistService.getWishlist(PageRequest.of(5, 10));
        assertTrue(page.getContent().isEmpty());
        assertEquals(1L, page.getTotalElements());
    }
}
