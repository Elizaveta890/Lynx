package com.example.lynx;

public class Role {
    public String roleId, name;  // "USER", "MODERATOR", "ADMIN"

    public Role() {}
    public Role(String roleId, String name) {
        this.roleId = roleId;
        this.name = name;
    }
}
