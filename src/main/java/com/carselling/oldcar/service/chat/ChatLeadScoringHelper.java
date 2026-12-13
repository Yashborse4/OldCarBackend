package com.carselling.oldcar.service.chat;

import com.carselling.oldcar.model.User;

/**
 * Pure lead scoring calculation for incoming vehicle inquiry chats.
 */
final class ChatLeadScoringHelper {

    private ChatLeadScoringHelper() {
    }

    static int calculateInitialLeadScore(User buyer, String message) {
        int score = 50;
        if (Boolean.TRUE.equals(buyer.getIsEmailVerified())) {
            score += 10;
        }
        if (buyer.getPhoneNumber() != null && !buyer.getPhoneNumber().isEmpty()) {
            score += 20;
        }
        if (message != null && message.length() > 50) {
            score += 5;
        }
        return Math.min(100, score);
    }
}
