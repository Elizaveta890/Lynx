package com.example.lynx;

import com.google.firebase.Timestamp;

import java.util.Arrays;
import java.util.List;

public class Chat {
    public String chatId;
    public String name;
    public List<String> participants;
    public String chatType;
    public String lastMessage;
    public Timestamp lastMessageTime;

    public Chat() {}

    public Chat(String chatId, String name, String otherUserId, String chatType) {
        this.chatId = chatId;
        this.name = name;
        this.participants = Arrays.asList(otherUserId);
        this.chatType = chatType;
    }
}
