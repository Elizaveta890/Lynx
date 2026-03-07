package com.example.lynx;

import androidx.appcompat.app.AlertDialog;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;

public class Authorization extends AppCompatActivity {

    private static final String TAG = "Authorization";

    private EditText emailEditText, passwordEditText;
    private Button loginButton;
    private TextView statusText, registerPrompt;
    private CoordinatorLayout coordinatorLayout;
    private LinearLayout googleSignInButton;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseAuth.getInstance().signOut();

        setContentView(R.layout.activity_authorization);
        initFirebase();
        initViews();
        setupClickListeners();
        setupRegisterLink();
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

    private boolean isParentEditText(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent instanceof EditText) {
                return true;
            }
            parent = parent.getParent();
        }
        return false;
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
    }

    private void initViews() {
        emailEditText = findViewById(R.id.emailEditText);
        passwordEditText = findViewById(R.id.passwordEditText);
        loginButton = findViewById(R.id.loginButton);
        statusText = findViewById(R.id.statusText);
        registerPrompt = findViewById(R.id.registerPrompt);
        coordinatorLayout = findViewById(R.id.coordinatorLayout);
        googleSignInButton = findViewById(R.id.googleSignInButton);
        googleSignInButton.setOnClickListener(v -> signInWithGoogle());
    }

    private void setupClickListeners() {
        loginButton.setOnClickListener(v -> attemptLogin());
    }

    private void signInWithGoogle() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        GoogleSignInClient googleSignInClient = GoogleSignIn.getClient(this, gso);

        Intent signInIntent = googleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, 9001);
    }

    private void setupRegisterLink() {
        registerPrompt.setOnClickListener(v -> {
            startActivity(new Intent(this, Registration.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            overridePendingTransition(0, 0);
            finish();
        });
    }

    private void attemptLogin() {
        if (!validateInputs()) return;

        String email = emailEditText.getText().toString().trim();
        String password = passwordEditText.getText().toString();

        statusText.setText("Авторизуемся...");
        statusText.setVisibility(View.VISIBLE);
        loginButton.setEnabled(false);

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    loginButton.setEnabled(true);

                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            if (user.isEmailVerified()) {
                                checkUserProfile(user.getUid());
                            } else {
                                showError("Email не подтвержден! Проверьте почту.");
                                mAuth.signOut();
                            }
                        }
                    } else {
                        showError("Неверный email или пароль");
                    }
                });
    }

    private void checkUserProfile(String userId) {
        db.collection("User").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!isFinishing() && !isDestroyed()) {
                        if (documentSnapshot.exists()) {
                            showSuccessToast();
                        } else {
                            showError("Профиль не найден. Обратитесь к администратору.");
                            mAuth.signOut();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isFinishing() && !isDestroyed()) {
                        showError("Ошибка проверки профиля: " + e.getMessage());
                        mAuth.signOut();
                    }
                    Log.e(TAG, "Profile check failed", e);
                });
    }

    private void showError(String message) {
        statusText.setText("");
        if (!isFinishing() && !isDestroyed()) {
            Snackbar.make(coordinatorLayout, message, Snackbar.LENGTH_LONG)
                    .setBackgroundTint(ContextCompat.getColor(this, android.R.color.holo_red_dark))
                    .setTextColor(ContextCompat.getColor(this, android.R.color.white))
                    .show();
        }
    }

    private void showSuccessToast() {
        String email = emailEditText.getText().toString().trim();

        AlertDialog.Builder builder = new AlertDialog.Builder(this, R.style.CustomAlertDialog);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_success, null);
        builder.setView(dialogView);

        TextView title = dialogView.findViewById(R.id.dialogTitle);
        TextView message = dialogView.findViewById(R.id.dialogMessage);
        TextView okButton = dialogView.findViewById(R.id.dialogOk);

        title.setText("Вход выполнен");
        message.setText("Добро пожаловать в Lynx!\n\n" + email);

        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        dialog.show();

        okButton.setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(Authorization.this, MapsActivity.class);
            startActivity(intent);
            finish();
        });
    }

    private boolean validateInputs() {
        boolean valid = true;

        String email = emailEditText.getText().toString().trim();
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailEditText.setError("Неверный email");
            showError("Введите корректный email");
            valid = false;
        } else {
            emailEditText.setError(null);
        }

        String password = passwordEditText.getText().toString().trim();
        if (TextUtils.isEmpty(password)) {
            passwordEditText.setError("Неверный пароль");
            showError("Введите корректный пароль");
            valid = false;
        } else {
            passwordEditText.setError(null);
        }

        return valid;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 9001) {
            if (data == null) {
                showError("Вход отменён");
                return;
            }

            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                if (account == null || account.getIdToken() == null) {
                    showError("Не удалось получить токен Google");
                    return;
                }

                AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
                mAuth.signInWithCredential(credential)
                        .addOnCompleteListener(this, taskAuth -> {
                            if (taskAuth.isSuccessful()) {
                                checkUserProfile(mAuth.getCurrentUser().getUid());
                            } else {
                                showError("Ошибка Firebase: " + taskAuth.getException().getMessage());
                            }
                        });
            } catch (ApiException e) {
                String errorMsg;
                int statusCode = e.getStatusCode();

                if (statusCode == 10) {
                    errorMsg = "Неверный web_client_id (проверьте SHA-1 и google-services.json)";
                } else if (statusCode == 12500) {
                    errorMsg = "Отменено пользователем";
                } else {
                    errorMsg = "Ошибка Google: " + statusCode + " (" + e.getMessage() + ")";
                }

                showError(errorMsg);
            }
        }
    }
}