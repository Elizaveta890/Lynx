package com.example.lynx;

import com.google.firebase.Timestamp;

public class Repost {
    public String repostId, authorId, postId, commentId;
    public Timestamp createdAt;

    public Repost() {}

    public Repost(String repostId,String authorId) {
        this.repostId = repostId;
        this.authorId = authorId;
    }
}
