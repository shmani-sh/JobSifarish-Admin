package com.jobSifarish.message.dto;

public final class ChatRoomUtils {

    private ChatRoomUtils() {
    }

    /**
     * Generates a deterministic conversation ID for 1-on-1 conversations based on participant user IDs.
     * e.g., for user 42 and user 15 -> "conv_15_42"
     */
    public static String getConversationId(Long userId1, Long userId2) {
        if (userId1 == null || userId2 == null) {
            return null;
        }
        long participantOneId = Math.min(userId1, userId2);
        long participantTwoId = Math.max(userId1, userId2);
        return "conv_" + participantOneId + "_" + participantTwoId;
    }

    /**
     * Backward-compatible alias for getConversationId.
     */
    public static String getChatRoomId(Long userId1, Long userId2) {
        return getConversationId(userId1, userId2);
    }
}
