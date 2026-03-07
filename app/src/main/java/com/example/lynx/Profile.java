package com.example.lynx;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class Profile extends AppCompatActivity {
    private ShapeableImageView profileImage;
    private TextView profileEmail, profileUsername, friendsCount, profileAbout;
    private Button editProfileBtn, addFriendBtn, messageBtn;

    private RecyclerView postsRecycler;
    private ProfilePostsAdapter postsAdapter;
    private final List<Post> postsList = new ArrayList<>();

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;
    private String profileUserId;
    private boolean isOwnProfile = false;
    private String profileImageBase64;
    private Bitmap profileBitmap;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        profileUserId = getIntent().getStringExtra("USER_ID");
        String usernameFromIntent = getIntent().getStringExtra("username");

        if (profileUserId == null) {
            profileUserId = getIntent().getStringExtra("userId");
        }

        if (profileUserId == null) {
            FirebaseAuth auth = FirebaseAuth.getInstance();
            if (auth.getCurrentUser() != null) {
                profileUserId = auth.getCurrentUser().getUid();
            }
        }

        setContentView(R.layout.activity_profile);
        initFirebase();
        initViews();
        setupClickListeners();
        loadProfileData();
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
            isOwnProfile = currentUserId.equals(profileUserId);
        }
    }

    private void initViews() {
        profileImage = findViewById(R.id.profileImage);
        profileEmail = findViewById(R.id.profileEmail);
        profileUsername = findViewById(R.id.profileUsername);
        friendsCount = findViewById(R.id.friendsCount);
        profileAbout = findViewById(R.id.profileAbout);
        editProfileBtn = findViewById(R.id.editProfileBtn);
        addFriendBtn = findViewById(R.id.addFriendBtn);
        messageBtn = findViewById(R.id.messageBtn);

        postsRecycler = findViewById(R.id.postsRecycler);
        postsRecycler.setLayoutManager(new LinearLayoutManager(this));

        postsAdapter = new ProfilePostsAdapter(postsList, this::base64ToBitmap);
        postsRecycler.setAdapter(postsAdapter);
    }

    private Bitmap base64ToBitmap(String base64) {
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    private void setupClickListeners() {
        editProfileBtn.setOnClickListener(v -> {
            if (isOwnProfile) {
                startActivity(new Intent(this, EditProfileActivity.class));
            }
        });

        addFriendBtn.setOnClickListener(v -> {
            Toast.makeText(this, "Запрос в друзья отправлен!", Toast.LENGTH_SHORT).show();
        });

        messageBtn.setOnClickListener(v -> {
            if (profileUserId == null) {
                Toast.makeText(this, "Пользователь недоступен", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("targetUserId", profileUserId);
            String username = profileUsername.getText().toString();
            intent.putExtra("targetUsername", username != null ? username.replace("@", "") : "");
            startActivity(intent);
        });
        profileImage.setOnClickListener(v -> {
            if (profileBitmap != null) {
                showImageFullscreen(profileBitmap);
            }
        });
    }

    private void loadProfileData() {
        if (profileUserId == null) return;

        db.collection("User").document(profileUserId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) return;

                    if (snapshot != null && snapshot.exists()) {
                        String email = snapshot.getString("email");
                        String username = snapshot.getString("username");
                        String about = snapshot.getString("about");
                        Long friends = snapshot.getLong("friendsCount") != null ?
                                snapshot.getLong("friendsCount") : 0L;

                        profileEmail.setText(email != null ? email : "Нет email");
                        profileUsername.setText(username != null ? "@" + username : "@user");
                        friendsCount.setText(friends + " друзей");
                        profileAbout.setText(about != null && !about.trim().isEmpty() ?
                                about : "Здесь пока нет информации о себе...");

                        String imageBase64 = snapshot.getString("image");
                        profileImageBase64 = imageBase64;

                        if (imageBase64 != null && !imageBase64.isEmpty()) {
                            try {
                                byte[] imageBytes = Base64.decode(imageBase64, Base64.DEFAULT);
                                Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);

                                profileBitmap = bitmap; // сохранение

                                profileImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                profileImage.setImageBitmap(bitmap);
                            } catch (Exception e) {
                                profileBitmap = null;
                                profileImage.setImageResource(R.drawable.default_profile);
                            }
                        } else {
                            profileBitmap = null;
                            profileImage.setImageResource(R.drawable.default_profile);
                        }
                    }
                    updateButtonsVisibility();
                    loadUserPosts();
                });
    }
    private void showImageFullscreen(Bitmap bitmap) {
        if (bitmap == null) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        ImageView imageView = new ImageView(this);
        imageView.setImageBitmap(bitmap);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        dialog.setContentView(imageView);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
            );
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(0x66000000) // полупрозрачный фон
            );
        }

        imageView.getLayoutParams().width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
        imageView.getLayoutParams().height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;

        imageView.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }
    private void loadUserPosts() {
        if (profileUserId == null) return;

        db.collection("Post")
                .whereEqualTo("authorId", profileUserId)
                .whereEqualTo("isPublished", true)
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null || snapshots == null) return;

                    postsList.clear();

                    if (snapshots.isEmpty()) {
                        postsAdapter.notifyDataSetChanged();
                        return;
                    }

                    for (com.google.firebase.firestore.DocumentSnapshot doc : snapshots) {
                        Post post = doc.toObject(Post.class);
                        if (post != null) {
                            postsList.add(post);
                        }
                    }
                    postsAdapter.notifyDataSetChanged();
                });
    }

    private void updateButtonsVisibility() {
        if (isOwnProfile) {
            editProfileBtn.setVisibility(View.VISIBLE);
            addFriendBtn.setVisibility(View.GONE);
            messageBtn.setVisibility(View.GONE);
        } else {
            editProfileBtn.setVisibility(View.GONE);
            addFriendBtn.setVisibility(View.VISIBLE);
            messageBtn.setVisibility(View.VISIBLE);
        }
    }

    public void onHomeClick(View view) {
        Intent intent = new Intent(this, Menu.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    public void onMapClick(View view) {
        Intent intent = new Intent(this, MapsActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    public void onPostAddClick(View view) {
        Intent intent = new Intent(this, PostActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    public void onChatClick(View view) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    public void onProfileClick(View view) {
        Intent intent = new Intent(this, Profile.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }
}