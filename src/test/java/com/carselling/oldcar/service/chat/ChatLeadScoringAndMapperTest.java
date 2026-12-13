package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.dto.chat.ChatMessageDto;
import com.carselling.oldcar.model.ChatMessage;
import com.carselling.oldcar.model.ChatRoom;
import com.carselling.oldcar.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatLeadScoringAndMapperTest {

    @Test
    void calculateInitialLeadScore_rewardsVerifiedPhoneAndLongMessage() {
        User buyer = new User();
        buyer.setIsEmailVerified(true);
        buyer.setPhoneNumber("+919876543210");

        int score = ChatLeadScoringHelper.calculateInitialLeadScore(buyer, "a".repeat(60));
        assertEquals(85, score);

        User bare = new User();
        assertEquals(50, ChatLeadScoringHelper.calculateInitialLeadScore(bare, "hi"));
    }

    @Test
    void toMessageDto_mapsCoreFields() {
        ChatRoom room = new ChatRoom();
        room.setId(7L);

        User sender = new User();
        sender.setId(3L);
        sender.setUsername("alice");

        ChatMessage message = ChatMessage.builder()
                .id(11L)
                .chatRoom(room)
                .sender(sender)
                .content("Is this still available?")
                .messageType(ChatMessage.MessageType.TEXT)
                .build();

        ChatMessageDto dto = ChatDtoMapper.toMessageDto(message);
        assertEquals(11L, dto.getId());
        assertEquals(7L, dto.getChatRoomId());
        assertEquals("alice", dto.getSender().getUsername());
        assertEquals("Is this still available?", dto.getContent());
    }
}
