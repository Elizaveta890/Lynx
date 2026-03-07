
package com.example.lynx;
import com.google.firebase.Timestamp;

public class User {
    public String userId;
    public String email;
    public String password;
    public String username;
    public String phone;
    public String image;

    public String about;
    public Timestamp lastSeen;
    public Timestamp createdAt;
    public int locationId;

    public User() {}
    public User(String userId, String username, String email, String phone) {
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.phone = phone;
        this.image = "";
        this.about = "";
    }
}
