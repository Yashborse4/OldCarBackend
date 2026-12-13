package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.dto.chat.GroupInviteDto;
import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.model.ChatGroupInvite;
import com.carselling.oldcar.model.ChatParticipant;
import com.carselling.oldcar.model.ChatRoom;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.ChatGroupInviteRepository;
import com.carselling.oldcar.repository.ChatParticipantRepository;
import com.carselling.oldcar.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages group chat invitations (send, accept, reject, list pending).
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ChatGroupInviteService {

    private final ChatAuthorizationService chatAuthorizationService;
    private final UserRepository userRepository;
    private final ChatParticipantRepository chatParticipantRepository;
    private final ChatGroupInviteRepository chatGroupInviteRepository;

    public void inviteUserToGroup(Long chatId, String username, Long inviterId) {
        log.info("Inviting user {} to chat ID: {} by inviter ID: {}", username, chatId, inviterId);

        ChatRoom chatRoom = chatAuthorizationService.assertCanViewChat(inviterId, chatId);
        chatAuthorizationService.assertIsAdmin(inviterId, chatId);

        if (chatRoom.getType() != ChatRoom.ChatType.GROUP && chatRoom.getType() != ChatRoom.ChatType.DEALER_NETWORK) {
            throw new BusinessException("Invites only supported for group chats");
        }

        User invitee = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        if (chatParticipantRepository.findByChatRoomIdAndUserId(chatId, invitee.getId()).isPresent()) {
            throw new BusinessException("User is already a participant");
        }

        if (chatGroupInviteRepository.existsByChatRoomIdAndInviteeId(chatId, invitee.getId())) {
            throw new BusinessException("Invite already pending for this user");
        }

        User inviter = userRepository.findById(inviterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + inviterId));

        ChatGroupInvite invite = ChatGroupInvite.builder()
                .chatRoom(chatRoom)
                .inviter(inviter)
                .invitee(invitee)
                .build();

        chatGroupInviteRepository.save(invite);
    }

    public void acceptGroupInvite(Long inviteId, Long userId) {
        ChatGroupInvite invite = findInviteForUser(inviteId, userId);

        ChatParticipant participant = ChatParticipant.builder()
                .chatRoom(invite.getChatRoom())
                .user(invite.getInvitee())
                .role(ChatParticipant.ParticipantRole.MEMBER)
                .isActive(true)
                .build();
        chatParticipantRepository.save(participant);
        chatGroupInviteRepository.delete(invite);
    }

    public void rejectGroupInvite(Long inviteId, Long userId) {
        ChatGroupInvite invite = findInviteForUser(inviteId, userId);
        chatGroupInviteRepository.delete(invite);
    }

    @Transactional(readOnly = true)
    public List<GroupInviteDto> getPendingInvites(Long userId) {
        return chatGroupInviteRepository.findByInviteeId(userId).stream()
                .map(invite -> GroupInviteDto.builder()
                        .id(invite.getId())
                        .chatRoomId(invite.getChatRoom().getId())
                        .chatRoomName(invite.getChatRoom().getName())
                        .inviterId(invite.getInviter().getId())
                        .inviterName(invite.getInviter().getDisplayName())
                        .createdAt(invite.getCreatedAt())
                        .build())
                .toList();
    }

    private ChatGroupInvite findInviteForUser(Long inviteId, Long userId) {
        ChatGroupInvite invite = chatGroupInviteRepository.findById(inviteId)
                .orElseThrow(() -> new ResourceNotFoundException("Invite not found"));
        if (!invite.getInvitee().getId().equals(userId)) {
            throw new AccessDeniedException("This invite is not for you");
        }
        return invite;
    }
}
