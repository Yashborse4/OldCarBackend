package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.dto.chat.ChatMessageDto;
import com.carselling.oldcar.dto.chat.ChatParticipantDto;
import com.carselling.oldcar.dto.chat.ChatRoomDto;
import com.carselling.oldcar.model.ChatMessage;
import com.carselling.oldcar.model.ChatParticipant;
import com.carselling.oldcar.model.ChatRoom;

import java.util.List;

/**
 * Pure DTO mapping helpers for chat entities.
 */
final class ChatDtoMapper {

    private ChatDtoMapper() {
    }

    static ChatRoomDto toRoomDto(ChatRoom chatRoom, ChatMessage lastMessage, Long unreadCount) {
        List<ChatParticipant> participants = chatRoom.getParticipants() != null
                ? chatRoom.getParticipants().stream()
                        .filter(ChatParticipant::isActive)
                        .toList()
                : List.of();

        return ChatRoomDto.builder()
                .id(chatRoom.getId())
                .name(chatRoom.getName())
                .description(chatRoom.getDescription())
                .type(chatRoom.getType().name())
                .createdBy(ChatRoomDto.CreatedBy.builder()
                        .id(chatRoom.getCreatedBy().getId())
                        .username(chatRoom.getCreatedBy().getUsername())
                        .email(chatRoom.getCreatedBy().getEmail())
                        .displayName(chatRoom.getCreatedBy().getDisplayName())
                        .build())
                .isActive(chatRoom.isActive())
                .carId(chatRoom.getCar() != null ? chatRoom.getCar().getId() : null)
                .createdAt(chatRoom.getCreatedAt())
                .updatedAt(chatRoom.getUpdatedAt())
                .lastActivityAt(chatRoom.getLastActivityAt())
                .imageUrl(chatRoom.getImageUrl())
                .maxParticipants(chatRoom.getMaxParticipants())
                .participantCount(participants.size())
                .participants(participants.stream().map(ChatDtoMapper::toParticipantDto).toList())
                .unreadCount(unreadCount)
                .lastMessage(lastMessage != null ? ChatRoomDto.LastMessage.builder()
                        .id(lastMessage.getId())
                        .content(lastMessage.getContent())
                        .messageType(lastMessage.getMessageType().name())
                        .sender(lastMessage.getSender() != null ? ChatRoomDto.LastMessage.Sender.builder()
                                .id(lastMessage.getSender().getId())
                                .username(lastMessage.getSender().getUsername())
                                .build() : null)
                        .createdAt(lastMessage.getCreatedAt())
                        .build() : null)
                .status(chatRoom.getStatus() != null ? chatRoom.getStatus().name() : null)
                .leadScore(chatRoom.getLeadScore())
                .buyerName(chatRoom.getBuyerName())
                .buyerPhone(chatRoom.getBuyerPhone())
                .carInfo(chatRoom.getCar() != null ? ChatRoomDto.CarInfo.builder()
                        .id(chatRoom.getCar().getId())
                        .title(chatRoom.getCar().getFullName())
                        .price(chatRoom.getCar().getPrice() != null ? chatRoom.getCar().getPrice().doubleValue() : 0.0)
                        .imageUrl(chatRoom.getCar().getImages() != null && !chatRoom.getCar().getImages().isEmpty()
                                ? chatRoom.getCar().getImages().get(0)
                                : null)
                        .build() : null)
                .build();
    }

    static ChatMessageDto toMessageDto(ChatMessage message) {
        ChatMessageDto.ChatMessageDtoBuilder builder = ChatMessageDto.builder()
                .id(message.getId())
                .chatRoomId(message.getChatRoom().getId())
                .sender(message.getSender() != null ? ChatMessageDto.Sender.builder()
                        .id(message.getSender().getId())
                        .username(message.getSender().getUsername())
                        .displayName(message.getSender().getDisplayName())
                        .avatarUrl(message.getSender().getProfileImageUrl())
                        .build() : null)
                .content(message.getContent())
                .messageType(message.getMessageType().name())
                .isEdited(message.isEdited())
                .isDeleted(message.isDeleted())
                .createdAt(message.getCreatedAt())
                .updatedAt(message.getUpdatedAt())
                .editedAt(message.getEditedAt());

        if (message.getReplyTo() != null) {
            builder.replyTo(ChatMessageDto.ReplyTo.builder()
                    .id(message.getReplyTo().getId())
                    .content(message.getReplyTo().getContent())
                    .senderUsername(
                            message.getReplyTo().getSender() != null ? message.getReplyTo().getSender().getUsername()
                                    : "System")
                    .messageType(message.getReplyTo().getMessageType().name())
                    .build());
        }

        if (message.getFileUrl() != null) {
            builder.fileAttachment(ChatMessageDto.FileAttachment.builder()
                    .fileUrl(message.getFileUrl())
                    .fileName(message.getFileName())
                    .fileSize(message.getFileSize())
                    .mimeType(message.getMimeType())
                    .build());
        }

        if (message.getDeliveryStatus() != null) {
            builder.deliveryStatus(message.getDeliveryStatus().name());
        }

        return builder.build();
    }

    static ChatParticipantDto toParticipantDto(ChatParticipant participant) {
        return ChatParticipantDto.builder()
                .id(participant.getId())
                .user(ChatParticipantDto.UserInfo.builder()
                        .id(participant.getUser().getId())
                        .username(participant.getUser().getUsername())
                        .email(participant.getUser().getEmail())
                        .displayName(participant.getUser().getDisplayName())
                        .systemRole(participant.getUser().getRole().name())
                        .phoneNumber(participant.getUser().getPhoneNumber())
                        .build())
                .role(participant.getRole().name())
                .joinedAt(participant.getJoinedAt())
                .lastActivityAt(participant.getLastActivityAt())
                .isActive(participant.isActive())
                .build();
    }
}
