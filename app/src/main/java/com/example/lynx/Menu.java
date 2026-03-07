package com.example.lynx;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class Menu extends AppCompatActivity {

    private RecyclerView feedRecyclerView;
    private TextView emptyFeedText;
    private ProfilePostsAdapter feedAdapter;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        currentUserId = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getUid() : null;

        feedRecyclerView = findViewById(R.id.feedRecyclerView);
        emptyFeedText = findViewById(R.id.emptyFeedText);

        feedRecyclerView.setLayoutManager(new LinearLayoutManager(this));

        // можешь взять ProfilePostsAdapter, если он подходит по дизайну
        feedAdapter = new ProfilePostsAdapter(new ArrayList<>(), base64 -> {
            byte[] decodedBytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        });

        feedRecyclerView.setAdapter(feedAdapter);

        loadFeed();
    }

    private void loadFeed() {
        if (currentUserId == null) return;

        // 1. Загружаем друзей
        db.collection("User").document(currentUserId)
                .collection("Friends")
                .get()
                .addOnSuccessListener(friendsSnap -> {
                    List<String> authorIds = new ArrayList<>();
                    authorIds.add(currentUserId);

                    for (var doc : friendsSnap.getDocuments()) {
                        String friendId = doc.getString("friendId");
                        if (friendId != null) authorIds.add(friendId);
                    }

                    // 2. Загружаем просмотренные посты
                    db.collection("User").document(currentUserId)
                            .collection("SeenPosts")
                            .get()
                            .addOnSuccessListener(seenSnap -> {
                                List<String> seenPostIds = new ArrayList<>();
                                for (var d : seenSnap.getDocuments()) {
                                    seenPostIds.add(d.getId());
                                }

                                // 3. Загружаем посты авторов
                                fetchPostsForAuthors(authorIds, seenPostIds);
                            });
                });
    }

    private void fetchPostsForAuthors(List<String> authorIds, List<String> seenPostIds) {
        if (authorIds.isEmpty()) {
            showEmpty();
            return;
        }

        // Firestore whereIn max 10 значений, поэтому режем по 10
        List<Post> allPosts = new ArrayList<>();

        List<List<String>> chunks = new ArrayList<>();
        for (int i = 0; i < authorIds.size(); i += 10) {
            chunks.add(authorIds.subList(i, Math.min(i + 10, authorIds.size())));
        }

        final int totalChunks = chunks.size();
        final int[] done = {0};

        for (List<String> chunk : chunks) {
            db.collection("Post")
                    .whereIn("authorId", chunk)
                    .whereEqualTo("visibility", true)
                    .whereEqualTo("isPublished", true)
                    .get()
                    .addOnSuccessListener(snap -> {
                        for (var doc : snap.getDocuments()) {
                            Post p = doc.toObject(Post.class);
                            if (p != null &&
                                    !seenPostIds.contains(p.postId)) {
                                allPosts.add(p);
                            }
                        }

                        done[0]++;
                        if (done[0] == totalChunks) {
                            // все запросы завершены
                            onPostsLoaded(allPosts);
                        }
                    });
        }
    }

    private void onPostsLoaded(List<Post> posts) {
        if (posts.isEmpty()) {
            showEmpty();
            return;
        }

        // сортировка: новые -> старые
        posts.sort((p1, p2) -> {
            if (p1.createdAt == null || p2.createdAt == null) return 0;
            return p2.createdAt.toDate().compareTo(p1.createdAt.toDate());
        });

        feedAdapter.updatePosts(posts);
        emptyFeedText.setVisibility(View.GONE);
        feedRecyclerView.setVisibility(View.VISIBLE);

        // помечаем как просмотренные
        markPostsAsSeen(posts);
    }

    private void showEmpty() {
        feedAdapter.updatePosts(new ArrayList<>());
        feedRecyclerView.setVisibility(View.GONE);
        emptyFeedText.setVisibility(View.VISIBLE);
    }

    private void markPostsAsSeen(List<Post> posts) {
        for (Post p : posts) {
            if (p.postId == null) continue;

            db.collection("User").document(currentUserId)
                    .collection("SeenPosts")
                    .document(p.postId)
                    .set(new SeenPostEntry())
                    .addOnSuccessListener(a -> {})
                    .addOnFailureListener(e -> {});
        }
    }

    // Простой класс для записи
    public static class SeenPostEntry {
        public com.google.firebase.Timestamp seenAt = com.google.firebase.Timestamp.now();
        public SeenPostEntry() {}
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