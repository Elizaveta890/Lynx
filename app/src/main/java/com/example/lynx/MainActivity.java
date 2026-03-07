package com.example.lynx;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class MainActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initFirebase();

        new Handler(Looper.getMainLooper()).postDelayed(this::checkAuthStatus, 1000);
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
    }

    private void checkAuthStatus() {
        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser != null) {
            // ПОЛЬЗОВАТЕЛЬ АВТОРИЗОВАН → ProfileActivity
            checkEmailVerificationAndGoToProfile(currentUser);
        } else {
            // НЕ АВТОРИЗОВАН → AuthorizationActivity
            startActivity(new Intent(MainActivity.this, Authorization.class));
            finish();
        }
    }

    private void checkEmailVerificationAndGoToProfile(FirebaseUser user) {
        db.collection("User").document(user.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    Boolean emailVerified = documentSnapshot.getBoolean("emailVerified");

                    if (emailVerified != null && emailVerified) {
                        // Email верифицирован → ПРЯМО в Profile
                        startActivity(new Intent(MainActivity.this, Profile.class));
                        finish();
                    } else {
                        // Email НЕ верифицирован → Authorization для повторной проверки
                        startActivity(new Intent(MainActivity.this, Authorization.class));
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    startActivity(new Intent(MainActivity.this, Authorization.class));
                    finish();
                });
    }
}
