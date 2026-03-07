package com.example.lynx;

import com.google.firebase.Timestamp;

public class Comment {
    public String commentId, authorId, postId, text;
    public Timestamp createdAt, editedAt;
    public boolean isEdited;

    public Comment() {}

    public Comment(String commentId, String authorId, String postId, String text) {
        this.commentId = commentId;
        this.authorId = authorId;
        this.postId = postId;
        this.text = text;
    }
}

