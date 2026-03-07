package com.example.lynx;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.List;

public class Message {
    public String messageId, chatId, senderId, text;
    public Timestamp sentAt;
    public String status;        // "sent", "delivered", "read"
    public List<String> readBy;
    public String imageBase64;
    public Message() {}

    public Message(String messageId, String chatId, String senderId, String text) {
        this.messageId = messageId;
        this.chatId = chatId;
        this.senderId = senderId;
        this.text = text;
        this.sentAt = Timestamp.now();
        this.status = "sent";
        this.readBy = new ArrayList<>();
    }
}
