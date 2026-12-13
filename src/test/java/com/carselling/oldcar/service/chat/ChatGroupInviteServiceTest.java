package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.model.ChatGroupInvite;
import com.carselling.oldcar.model.ChatParticipant;
import com.carselling.oldcar.model.ChatRoom;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.ChatGroupInviteRepository;
import com.carselling.oldcar.repository.ChatParticipantRepository;
import com.carselling.oldcar.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatGroupInviteServiceTest {

    @Mock
    private ChatAuthorizationService chatAuthorizationService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ChatParticipantRepository chatParticipantRepository;
    @Mock
    private ChatGroupInviteRepository chatGroupInviteRepository;

    @InjectMocks
    private ChatGroupInviteService inviteService;

    private User inviter;
    private User invitee;
    private ChatRoom groupChat;

    @BeforeEach
    void setUp() {
        inviter = new User();
        inviter.setId(1L);
        inviter.setUsername("admin");

        invitee = new User();
        invitee.setId(2L);
        invitee.setUsername("bob");

        groupChat = new ChatRoom();
        groupChat.setId(10L);
        groupChat.setName("Dealers");
        groupChat.setType(ChatRoom.ChatType.GROUP);
    }

    @Test
    void inviteUserToGroup_savesInviteWhenValid() {
        when(chatAuthorizationService.assertCanViewChat(1L, 10L)).thenReturn(groupChat);
        when(userRepository.findByUsername("bob")).thenReturn(Optional.of(invitee));
        when(chatParticipantRepository.findByChatRoomIdAndUserId(10L, 2L)).thenReturn(Optional.empty());
        when(chatGroupInviteRepository.existsByChatRoomIdAndInviteeId(10L, 2L)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(inviter));

        inviteService.inviteUserToGroup(10L, "bob", 1L);
        verify(chatGroupInviteRepository).save(any(ChatGroupInvite.class));
    }

    @Test
    void inviteUserToGroup_rejectsPrivateChat() {
        groupChat.setType(ChatRoom.ChatType.PRIVATE);
        when(chatAuthorizationService.assertCanViewChat(1L, 10L)).thenReturn(groupChat);

        assertThrows(BusinessException.class, () -> inviteService.inviteUserToGroup(10L, "bob", 1L));
    }

    @Test
    void acceptGroupInvite_addsParticipantAndDeletesInvite() {
        ChatGroupInvite invite = ChatGroupInvite.builder()
                .id(5L).chatRoom(groupChat).inviter(inviter).invitee(invitee).build();
        when(chatGroupInviteRepository.findById(5L)).thenReturn(Optional.of(invite));

        inviteService.acceptGroupInvite(5L, 2L);
        verify(chatParticipantRepository).save(any(ChatParticipant.class));
        verify(chatGroupInviteRepository).delete(invite);
    }

    @Test
    void acceptGroupInvite_deniesWrongUser() {
        ChatGroupInvite invite = ChatGroupInvite.builder()
                .id(5L).chatRoom(groupChat).inviter(inviter).invitee(invitee).build();
        when(chatGroupInviteRepository.findById(5L)).thenReturn(Optional.of(invite));

        assertThrows(AccessDeniedException.class, () -> inviteService.acceptGroupInvite(5L, 999L));
        verify(chatParticipantRepository, never()).save(any());
    }
}
