package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.model.ChatParticipant;
import com.carselling.oldcar.model.ChatRoom;
import com.carselling.oldcar.repository.ChatParticipantRepository;
import com.carselling.oldcar.repository.ChatRoomRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatAuthorizationServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;
    @Mock
    private ChatParticipantRepository chatParticipantRepository;

    @InjectMocks
    private ChatAuthorizationService authService;

    @Test
    void assertCanViewChat_throwsWhenMissingOrInactiveOrNotParticipant() {
        when(chatRoomRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.assertCanViewChat(10L, 1L));

        ChatRoom inactive = new ChatRoom();
        inactive.setId(2L);
        inactive.setActive(false);
        when(chatRoomRepository.findById(2L)).thenReturn(Optional.of(inactive));
        assertThrows(BusinessException.class, () -> authService.assertCanViewChat(10L, 2L));

        ChatRoom active = new ChatRoom();
        active.setId(3L);
        active.setActive(true);
        when(chatRoomRepository.findById(3L)).thenReturn(Optional.of(active));
        when(chatParticipantRepository.findByChatRoomIdAndUserIdAndIsActiveTrue(3L, 10L))
                .thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> authService.assertCanViewChat(10L, 3L));
    }

    @Test
    void assertIsAdmin_allowsAdminAndRejectsMember() {
        ChatParticipant member = ChatParticipant.builder().role(ChatParticipant.ParticipantRole.MEMBER).build();
        ChatParticipant admin = ChatParticipant.builder().role(ChatParticipant.ParticipantRole.ADMIN).build();

        when(chatParticipantRepository.findByChatRoomIdAndUserId(3L, 10L)).thenReturn(Optional.of(member));
        assertThrows(AccessDeniedException.class, () -> authService.assertIsAdmin(10L, 3L));

        when(chatParticipantRepository.findByChatRoomIdAndUserId(3L, 1L)).thenReturn(Optional.of(admin));
        assertDoesNotThrow(() -> authService.assertIsAdmin(1L, 3L));
    }
}
