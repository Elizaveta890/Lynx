// ChatParticipant.java - ИСПРАВЛЕНО (Int ключи)
package com.example.lynx;
import com.google.firebase.Timestamp;

public class ChatParticipant {
    public String chatId;
    public String userId;
    public Timestamp joinedAt;
    public String roleInChat;

    public ChatParticipant() {}
    public ChatParticipant(String chatId, String userId, String role) {
        this.chatId = chatId;
        this.userId = userId;
        this.roleInChat = role;
    }
}
