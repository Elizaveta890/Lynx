package com.example.lynx;

import java.util.UUID;

// Tag.java
public class Tag {
    public String tagId, name;

    public Tag() {}

    public Tag(String name) {
        this.tagId = UUID.randomUUID().toString();
        this.name = name.toLowerCase();
    }
}

