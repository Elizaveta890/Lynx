package com.example.lynx;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.List;

public class UserSearchActivity extends AppCompatActivity {

    private EditText searchEditText;
    private RecyclerView usersRecyclerView;
    private ProgressBar progressBar;
    private TextView emptyText;
    private UserSearchAdapter adapter;
    private List<User> usersList;
    private FirebaseFirestore db;
    private String currentUserId;
    private String lastQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_search);

        initFirebase();
        initViews();
        setupSearch();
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
    private void initFirebase() {
        db = FirebaseFirestore.getInstance();
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }
    }

    private void initViews() {
        searchEditText = findViewById(R.id.searchEditText);
        usersRecyclerView = findViewById(R.id.usersRecyclerView);
        progressBar = findViewById(R.id.progressBar);
        emptyText = findViewById(R.id.emptyText);

        usersList = new ArrayList<>();
        adapter = new UserSearchAdapter(usersList, this::onUserClick);
        usersRecyclerView.setAdapter(adapter);
        usersRecyclerView.setLayoutManager(new LinearLayoutManager(this));
    }

    private void setupSearch() {
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim();

                if (query.length() >= 2 && !query.equals(lastQuery)) {
                    lastQuery = query;
                    searchUsersByUsernameAndPhone(query);
                } else if (query.isEmpty()) {
                    showEmptyState();
                }
            }
        });
    }

    private void searchUsersByUsernameAndPhone(String query) {
        showProgress(true);

        // ПОИСК ПО USERNAME
        db.collection("User")
                .orderBy("username")
                .startAt(query)
                .endAt(query + "\uf8ff")
                .get()
                .addOnSuccessListener(querySnapshotUsername -> {
                    // ПОИСК ПО TELEPHONE
                    db.collection("User")
                            .orderBy("phone")
                            .startAt(query)
                            .endAt(query + "\uf8ff")
                            .get()
                            .addOnSuccessListener(querySnapshotPhone -> {
                                showProgress(false);
                                usersList.clear();

                                // Username результаты
                                for (var document : querySnapshotUsername.getDocuments()) {
                                    String userId = document.getId();
                                    User user = document.toObject(User.class);
                                    if (user != null && !user.userId.equals(currentUserId)) {
                                        usersList.add(user);
                                    }
                                }

                                // Phone результаты (уникальные)
                                for (var document : querySnapshotPhone.getDocuments()) {
                                    String userId = document.getId();
                                    User user = document.toObject(User.class);
                                    if (user != null && !user.userId.equals(currentUserId) &&
                                            !containsUser(usersList, userId)) {
                                        usersList.add(user);
                                    }
                                }

                                adapter.notifyDataSetChanged();

                                if (usersList.isEmpty()) {
                                    showEmptyState();
                                } else {
                                    showResults();
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    showProgress(false);
                    showEmptyState();
                });
    }

    private boolean containsUser(List<User> users, String userId) {
        for (User user : users) {
            if (user.userId.equals(userId)) {
                return true;
            }
        }
        return false;
    }


    private void showProgress(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        emptyText.setVisibility(View.GONE);
        usersRecyclerView.setVisibility(View.GONE);
    }

    private void showEmptyState() {
        progressBar.setVisibility(View.GONE);
        emptyText.setText("Пользователи не найдены");
        emptyText.setVisibility(View.VISIBLE);
        usersRecyclerView.setVisibility(View.GONE);
    }

    private void showResults() {
        progressBar.setVisibility(View.GONE);
        emptyText.setVisibility(View.GONE);
        usersRecyclerView.setVisibility(View.VISIBLE);
    }

    private void onUserClick(User user) {
        Intent intent = new Intent(this, Profile.class);
        intent.putExtra("userId", user.userId);
        intent.putExtra("username", user.username);
        startActivity(intent);
        finish();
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
