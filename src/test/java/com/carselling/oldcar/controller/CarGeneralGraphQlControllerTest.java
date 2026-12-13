package com.carselling.oldcar.controller;

import com.carselling.oldcar.dto.graphql.CarGraphQLDto;
import com.carselling.oldcar.dto.user.UserSummary;
import com.carselling.oldcar.model.Role;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.service.graphql.CarGraphQlService;
import org.dataloader.DataLoader;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

class CarGeneralGraphQlControllerTest {

    @Test
    void ownerResolverPopulatesNonNullRole() throws Exception {
        CarGraphQlService service = Mockito.mock(CarGraphQlService.class);
        CarGeneralGraphQlController controller = new CarGeneralGraphQlController(service);

        User ownerEntity = User.builder()
                .id(42L)
                .firstName("Alex")
                .lastName("Dealer")
                .role(Role.DEALER)
                .build();

        UserSummary stubOwner = UserSummary.builder().id(42L).build();
        CarGraphQLDto carDto = CarGraphQLDto.builder().owner(stubOwner).build();

        @SuppressWarnings("unchecked")
        DataLoader<Long, User> userLoader = Mockito.mock(DataLoader.class);
        when(userLoader.load(42L)).thenReturn(CompletableFuture.completedFuture(ownerEntity));

        UserSummary resolved = controller.owner(carDto, userLoader).get();
        assertNotNull(resolved);
        assertEquals(42L, resolved.getId());
        assertEquals("DEALER", resolved.getRole());
    }
}
