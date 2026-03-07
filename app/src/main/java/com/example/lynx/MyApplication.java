package com.example.lynx;

import android.app.Application;
import com.yandex.mapkit.MapKitFactory;

public class MyApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        MapKitFactory.setApiKey(getString(R.string.yandex_maps_api_key));
        MapKitFactory.initialize(this);
    }
}
