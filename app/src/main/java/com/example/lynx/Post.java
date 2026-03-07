package com.example.lynx;

import com.google.firebase.Timestamp;

public class Post {
    public String postId;
    public String authorId;
    public String text;
    public Timestamp createdAt;
    public Timestamp updatedAt;
    public boolean isPublished;
    public boolean visibility;

    public Post() {
    }

    public Post(String postId, String authorId) {
        this.postId = postId;
        this.authorId = authorId;
        this.isPublished = false;
        this.visibility = true;
    }
}