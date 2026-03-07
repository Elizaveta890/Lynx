package com.example.lynx;


import com.google.firebase.Timestamp;

public class UserLocation {
    public String locationId;
    public double latitude, longitude;
    public Timestamp timestamp;
    public boolean isVisible;

    public UserLocation() {}

    public UserLocation(String locationId, double lat, double lng) {
        this.locationId = locationId;
        this.latitude = lat;
        this.longitude = lng;
        this.isVisible = true;
    }
}
