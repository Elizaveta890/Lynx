package com.example.lynx;

import com.google.firebase.Timestamp;

public class Like {
    public String likeId, userId, commentId, postId;
    public Timestamp createdAt;

    public Like() {}

    public Like(String likeId,String userId) {
        this.likeId = likeId;
        this.userId = userId;
    }
}

