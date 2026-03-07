package com.example.lynx;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import com.yandex.mapkit.Animation;
import com.yandex.mapkit.MapKitFactory;
import com.yandex.mapkit.geometry.Point;
import com.yandex.mapkit.map.CameraPosition;
import com.yandex.mapkit.map.MapObjectCollection;
import com.yandex.mapkit.map.PlacemarkMapObject;
import com.yandex.mapkit.map.TextStyle;
import com.yandex.mapkit.mapview.MapView;
import com.yandex.mapkit.user_location.UserLocationLayer;
import com.yandex.runtime.image.ImageProvider;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MapsActivity extends AppCompatActivity {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final long LOCATION_TIMEOUT_MINUTES = 2;

    private MapView mapView;
    private TextView locationTitle, locationAddress;
    private LinearLayout locationPrompt;
    private Button enableLocationBtn;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private UserLocationLayer userLocationLayer;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;
    private MapObjectCollection mapObjects;
    private final Map<String, PlacemarkMapObject> userMarkers = new ConcurrentHashMap<>();
    private CoordinatorLayout coordinatorLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maps);

        initViews();
        initFirebase();
        initMap();
        initLocationServices();
        setupLocationCallback();
        checkLocationPermission();
    }

    private void hideKeyboard() {
        View currentFocus = getCurrentFocus();
        if (currentFocus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(currentFocus.getWindowToken(), 0);
        }
    }
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            View v = getCurrentFocus();
            if (v instanceof EditText) {
                Rect outRect = new Rect();
                v.getGlobalVisibleRect(outRect);
                if (!outRect.contains((int)ev.getRawX(), (int)ev.getRawY())) {
                    hideKeyboard();
                }
            } else {
                hideKeyboard();
            }
        }
        return super.dispatchTouchEvent(ev);
    }
    private void initViews() {
        locationTitle = findViewById(R.id.locationTitle);
        locationAddress = findViewById(R.id.locationAddress);
        locationPrompt = findViewById(R.id.locationPrompt);
        enableLocationBtn = findViewById(R.id.enableLocationBtn);
        coordinatorLayout = findViewById(R.id.coordinatorLayout);

        ImageButton searchUsersBtn = findViewById(R.id.searchUsersBtn);
        if (searchUsersBtn != null) {
            searchUsersBtn.setOnClickListener(v -> {
                Intent intent = new Intent(this, UserSearchActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                startActivity(intent);
                overridePendingTransition(0, 0);
                finish();
            });
        }

        enableLocationBtn.setOnClickListener(v -> requestLocationPermission());
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        } else {
            Toast.makeText(this, "Требуется авторизация", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
    }

    private void initMap() {
        mapView = findViewById(R.id.mapview);
        if (mapView != null) {
            mapView.getMap().move(
                    new CameraPosition(new Point(55.75, 49.12), 12.0f, 0, 0),
                    new Animation(Animation.Type.SMOOTH, 1.0f), null);
            mapObjects = mapView.getMap().getMapObjects().addCollection();
        }
        setupUserLocationLayer();
    }

    private void setupUserLocationLayer() {
        try {
            userLocationLayer = MapKitFactory.getInstance().createUserLocationLayer(mapView.getMapWindow());
            userLocationLayer.setVisible(true);
        } catch (Exception ignored) {}
    }



    private void initLocationServices() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) return;
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    updateLocationInfo(location);
                    saveUserLocation(location);
                }
            }
        };
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            locationPrompt.setVisibility(View.GONE);
            startLocationUpdates();
            loadActiveUsers();
        } else {
            locationPrompt.setVisibility(View.VISIBLE);
        }
    }

    private void requestLocationPermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                LOCATION_PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            locationPrompt.setVisibility(View.GONE);
            startLocationUpdates();
            loadActiveUsers();
            showSnackbar("Геолокация включена");
        } else {
            showSnackbar("Нужен доступ к геолокации");
        }
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create();
        locationRequest.setInterval(30000);  // 30 сек
        locationRequest.setFastestInterval(10000); // 10 сек
        locationRequest.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null);
        loadActiveUsers();
    }

    @SuppressLint("SetTextColorFromContext")
    private void updateLocationInfo(Location location) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(
                    location.getLatitude(), location.getLongitude(), 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                String addressText = address.getAddressLine(0);
                if (addressText != null) {
                    locationTitle.setText("Ваше местоположение");
                    locationAddress.setText(addressText);
                    return;
                }
            }
        } catch (IOException e) {
            Log.e("MapsActivity", "Geocoder error", e);
        }

        locationTitle.setText("Координаты");
        locationAddress.setText(String.format(Locale.getDefault(),
                "Широта: %.5f\nДолгота: %.5f",
                location.getLatitude(), location.getLongitude()));

        locationAddress.setTextColor(getResources().getColor(android.R.color.black));
        saveUserLocation(location);
    }

    private void saveUserLocation(Location location) {
        if (currentUserId == null) return;

        Map<String, Object> locationData = new HashMap<>();
        locationData.put("userId", currentUserId);
        locationData.put("latitude", location.getLatitude());
        locationData.put("longitude", location.getLongitude());
        locationData.put("timestamp", Timestamp.now());
        locationData.put("isOnline", true);

        db.collection("onlineUsers")
                .document(currentUserId)
                .set(locationData);
    }

    private void loadActiveUsers() {
        long timeoutSecondsAgo = LOCATION_TIMEOUT_MINUTES * 60;

        db.collection("onlineUsers")
                .whereGreaterThanOrEqualTo("timestamp",
                        new Timestamp(
                                (System.currentTimeMillis() / 1000) - timeoutSecondsAgo,
                                0
                        ))
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) return;

                    mapObjects.clear();
                    userMarkers.clear();

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String userId = doc.getString("userId");
                        if (userId != null && !userId.equals(currentUserId)) {
                            Double lat = doc.getDouble("latitude");
                            Double lng = doc.getDouble("longitude");
                            if (lat != null && lng != null) {
                                loadUserProfile(userId, lat, lng);
                            }
                        }
                    }
                });
    }

    private void loadUserProfile(String userId, double latitude, double longitude) {
        db.collection("User").document(userId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || !snapshot.exists()) {
                        Log.w("MapsActivity", "User not found: " + userId);
                        return;
                    }

                    String username = snapshot.getString("username");
                    String imageBase64 = snapshot.getString("image");

                    if (username == null) {
                        username = "user_" + userId.substring(0, 6);
                    }

                    Log.d("MapsActivity", "Loaded user: " + username + ", avatar length: " +
                            (imageBase64 != null ? imageBase64.length() : 0));

                    Point point = new Point(latitude, longitude);
                    PlacemarkMapObject marker = createUserMarker(point, imageBase64, username, userId);
                    userMarkers.put(userId, marker);
                });
    }


    private PlacemarkMapObject createUserMarker(Point point, String imageBase64, String username, String userId) {
        PlacemarkMapObject marker = mapObjects.addPlacemark(point);

        // КРУЖОК С АВАТАРКОЙ
        Bitmap avatarBitmap = createAvatarBitmap(imageBase64, 80);
        marker.setIcon(ImageProvider.fromBitmap(avatarBitmap));

        // USERNAME СНИЗУ
        TextStyle textStyle = new TextStyle();
        textStyle.setSize(14);
        textStyle.setColor(0xFFFFFFFF);           // Белый
        textStyle.setOutlineColor(0xFF000000);    // Черный
        textStyle.setOutlineWidth(2);
        textStyle.setOffsetFromIcon(true);
        textStyle.setPlacement(TextStyle.Placement.BOTTOM);


        marker.setText(username, textStyle);

        marker.setOpacity(0.95f);
        marker.setDraggable(false);

        marker.addTapListener((mapObject, point1) -> {
            Intent intent = new Intent(this, Profile.class);
            intent.putExtra("userId", userId);
            intent.putExtra("username", username);
            startActivity(intent);
            return true;
        });

        return marker;
    }

    private Bitmap createAvatarBitmap(String imageBase64, int size) {
        // ОСНОВНОЙ canvas
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas mainCanvas = new Canvas(output);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Белый фон
        paint.setColor(Color.WHITE);
        mainCanvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);

        // Черная обводка
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
        paint.setColor(Color.BLACK);
        mainCanvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, paint);

        Bitmap avatarContent = createCircularAvatarContent(imageBase64, size - 8);
        if (avatarContent != null) {
            Rect dstRect = new Rect(4, 4, size - 4, size - 4);
            mainCanvas.drawBitmap(avatarContent, null, dstRect, null);
            avatarContent.recycle();
        }

        return output;
    }

    private Bitmap createCircularAvatarContent(String imageBase64, int avatarSize) {
        Bitmap avatarBitmap = Bitmap.createBitmap(avatarSize, avatarSize, Bitmap.Config.ARGB_8888);
        Canvas avatarCanvas = new Canvas(avatarBitmap);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        if (imageBase64 != null && !imageBase64.isEmpty()) {
            try {
                String cleanBase64 = imageBase64.contains(",") ? imageBase64.split(",")[1] : imageBase64;
                byte[] bytes = Base64.decode(cleanBase64, Base64.DEFAULT);
                Bitmap original = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);

                if (original != null) {
                    // Прозрачный фон
                    avatarCanvas.drawColor(Color.TRANSPARENT);

                    // Круглая маска
                    paint.setColor(Color.WHITE);
                    avatarCanvas.drawCircle(avatarSize / 2f, avatarSize / 2f, avatarSize / 2f, paint);

                    // SRC_IN режим
                    paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));

                    // Рисуем аватар
                    Rect srcRect = new Rect(0, 0, original.getWidth(), original.getHeight());
                    Rect dstRect = new Rect(0, 0, avatarSize, avatarSize);
                    avatarCanvas.drawBitmap(original, srcRect, dstRect, paint);

                    paint.setXfermode(null); // Отключаем режим
                    original.recycle();
                    return avatarBitmap;
                }
            } catch (Exception e) {
                Log.e("MapsActivity", "Avatar error: " + e.getMessage());
            }
        }

        // Дефолт иконка
        paint.setXfermode(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(28f);
        paint.setColor(Color.GRAY);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        avatarCanvas.drawText("👤", avatarSize / 2f, avatarSize / 2f + 10f, paint);

        return avatarBitmap;
    }



    private void showSnackbar(String message) {
        if (coordinatorLayout != null) {
            Snackbar.make(coordinatorLayout, message, Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onStop() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        if (mapView != null) {
            mapView.onStop();
        }
        MapKitFactory.getInstance().onStop();
        super.onStop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        MapKitFactory.getInstance().onStart();
        if (mapView != null) {
            mapView.onStart();
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    public void onHomeClick(View view) { navigateTo(Menu.class); }
    public void onMapClick(View view) { navigateTo(MapsActivity.class); }
    public void onPostAddClick(View view) { navigateTo(PostActivity.class); }
    public void onChatClick(View view) { navigateTo(ChatActivity.class); }
    public void onProfileClick(View view) { navigateTo(Profile.class); }

    private void navigateTo(Class<?> clazz) {
        startActivity(new Intent(this, clazz).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        overridePendingTransition(0, 0);
        finish();
    }

}
