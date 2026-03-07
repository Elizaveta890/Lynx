package com.example.lynx;

public class Image {
    public String imageId;
    public String base64;
    public String postId;
    public String messageId;
    public String commentId;
    public String followerCommentId;

    public Image() {}

    public Image(String imageId, String base64) {
        this.imageId = imageId;
        this.base64 = base64;
    }
}