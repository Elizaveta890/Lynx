package com.example.lynx;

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
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class Registration extends AppCompatActivity {

    private static final String TAG = "Registration";
    private static final int RC_GOOGLE_SIGN_IN = 9002;

    private EditText nameEditText, emailEditText, phoneEditText, passwordEditText, confirmPasswordEditText;
    private Button registerBtn, verifyEmailBtn;
    private TextView statusText, toAuthorization;
    private CoordinatorLayout coordinatorLayout;
    private LinearLayout googleSignUpButton;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private GoogleSignInClient googleSignInClient;

    private String pendingName, pendingEmail, pendingPhone, pendingPassword;

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{3,20}$");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registration);

        initFirebase();
        initViews();
        setupGoogleSignIn();

        toAuthorization.setOnClickListener(v -> {
            startActivity(new Intent(this, Authorization.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            overridePendingTransition(0, 0);
            finish();
        });

        setupClickListeners();
        hideVerificationUI();
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
    }

    private void initViews() {
        nameEditText = findViewById(R.id.nameEditText);
        emailEditText = findViewById(R.id.emailEditText);
        phoneEditText = findViewById(R.id.phoneEditText);
        passwordEditText = findViewById(R.id.passwordEditText);
        confirmPasswordEditText = findViewById(R.id.confirmPasswordEditText);

        registerBtn = findViewById(R.id.registerButton);
        verifyEmailBtn = findViewById(R.id.verifyEmailBtn);
        statusText = findViewById(R.id.statusText);
        coordinatorLayout = findViewById(R.id.coordinatorLayout);
        toAuthorization = findViewById(R.id.loginPrompt);
        googleSignUpButton = findViewById(R.id.googleSignUpButton);
    }

    private void setupGoogleSignIn() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        googleSignUpButton.setOnClickListener(v -> signInWithGoogle());
    }

    private void signInWithGoogle() {
        Intent signInIntent = googleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, RC_GOOGLE_SIGN_IN);
    }

    private void handleGoogleAccount(GoogleSignInAccount account) {
        if (account == null || account.getIdToken() == null) {
            showError("Не удалось получить данные Google");
            return;
        }

        statusText.setText("Обработка аккаунта Google...");
        statusText.setVisibility(View.VISIBLE);

        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            checkOrCreateGoogleProfile(user, account.getDisplayName(), account.getEmail());
                        }
                    } else {
                        showError("Ошибка Firebase: " + task.getException().getMessage());
                    }
                });
    }

    private void checkOrCreateGoogleProfile(FirebaseUser user, String googleName, String googleEmail) {
        String userId = user.getUid();

        db.collection("User").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // Профиль уже есть — это вход
                        statusText.setText("Вход выполнен!");
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            startActivity(new Intent(Registration.this, MapsActivity.class));
                            finish();
                        }, 1500);
                    } else {
                        // Профиля нет — создаём (регистрация)
                        String username = generateUsernameFromEmail(googleEmail);
                        saveGoogleProfile(user, username, googleEmail);
                    }
                })
                .addOnFailureListener(e -> {
                    showError("Ошибка проверки профиля: " + e.getMessage());
                });
    }

    private void saveGoogleProfile(FirebaseUser user, String username, String email) {
        statusText.setText("Создаём профиль...");

        Map<String, Object> userData = new HashMap<>();
        userData.put("userId", user.getUid());
        userData.put("username", username);
        userData.put("email", email);
        userData.put("phone", "");
        userData.put("phone_verified", false);
        userData.put("role", "USER");
        userData.put("createdAt", Timestamp.now());
        userData.put("emailVerified", true);
        userData.put("auth_provider", "google");

        db.collection("User")
                .document(user.getUid())
                .set(userData)
                .addOnSuccessListener(aVoid -> {
                    statusText.setText("Профиль создан!");
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        startActivity(new Intent(Registration.this, MapsActivity.class));
                        finish();
                    }, 1500);
                })
                .addOnFailureListener(e -> {
                    showError("Ошибка создания профиля: " + e.getMessage());
                    mAuth.signOut();
                });
    }

    private String generateUsernameFromEmail(String email) {
        String base = email.split("@")[0].toLowerCase().replaceAll("[^a-z0-9_.-]", "_");
        if (base.length() < 3) base = base + "user";
        return base.substring(0, Math.min(base.length(), 20));
    }

    private void setupClickListeners() {
        registerBtn.setOnClickListener(v -> validateAndStartRegistration());
        verifyEmailBtn.setOnClickListener(v -> onVerifyEmailClick());
    }

    private void onVerifyEmailClick() {
        if (verifyEmailBtn.getText().toString().contains("Проверить")) {
            checkEmailVerification();
        }
    }

    private void validateAndStartRegistration() {
        if (!validateInputs()) return;

        pendingName = nameEditText.getText().toString().trim();
        pendingEmail = emailEditText.getText().toString().trim();
        pendingPhone = phoneEditText.getText().toString().trim();
        pendingPassword = passwordEditText.getText().toString();

        checkUsernameUniqueness();
    }

    private void checkUsernameUniqueness() {
        String username = pendingName.toLowerCase().replaceAll("[^a-z0-9_.-]", "_");

        statusText.setText("🔍 Проверяем уникальность...");
        statusText.setVisibility(View.VISIBLE);
        registerBtn.setEnabled(false);

        db.collection("User")
                .whereEqualTo("username", username)
                .get()
                .addOnCompleteListener(task -> {
                    registerBtn.setEnabled(true);

                    if (task.isSuccessful()) {
                        if (!task.getResult().isEmpty()) {
                            statusText.setText("Имя '" + pendingName + "' занято");
                        } else {
                            statusText.setText("Имя свободно, создаём аккаунт...");
                            createAccount();
                        }
                    } else {
                        statusText.setText("Ошибка проверки: " + task.getException().getMessage());
                    }
                });
    }

    private void createAccount() {
        mAuth.createUserWithEmailAndPassword(pendingEmail, pendingPassword)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            statusText.setText("Отправляем письмо на " + pendingEmail);
                            sendVerificationEmail(user);
                        }
                    } else {
                        statusText.setText("Регистрация: " + getFirebaseErrorMessage(task.getException().getMessage()));
                    }
                });
    }

    private void sendVerificationEmail(FirebaseUser user) {
        user.sendEmailVerification()
                .addOnSuccessListener(aVoid -> {
                    statusText.setText("Письмо отправлено!\n🔗 Откройте почту → ссылка → вернитесь → 'Проверить'");
                    registerBtn.setVisibility(View.GONE);
                    verifyEmailBtn.setVisibility(View.VISIBLE);
                    verifyEmailBtn.setText("Проверить email");
                })
                .addOnFailureListener(e -> {
                    statusText.setText("Ошибка письма: " + e.getMessage());
                    registerBtn.setVisibility(View.GONE);
                    verifyEmailBtn.setVisibility(View.VISIBLE);
                    verifyEmailBtn.setText("Проверить email");
                });
    }

    private void checkEmailVerification() {
        statusText.setText("Проверяем email...");
        verifyEmailBtn.setEnabled(false);

        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            user.reload().addOnCompleteListener(task -> {
                verifyEmailBtn.setEnabled(true);
                if (user.isEmailVerified()) {
                    statusText.setText("Сохраняем профиль...");
                    saveUserProfile(user);
                } else {
                    statusText.setText("Email не подтверждён. Проверьте почту!");
                }
            });
        }
    }

    private void saveUserProfile(FirebaseUser user) {
        String userId = user.getUid();

        Map<String, Object> userData = new HashMap<>();
        userData.put("userId", userId);
        userData.put("username", pendingName.toLowerCase().replaceAll("[^a-z0-9_.-]", "_"));
        userData.put("email", pendingEmail);
        userData.put("phone", pendingPhone);
        userData.put("phone_verified", false);
        userData.put("role", "USER");
        userData.put("createdAt", Timestamp.now());
        userData.put("emailVerified", true);
        userData.put("auth_provider", "email");

        db.collection("User")
                .document(userId)
                .set(userData)
                .addOnSuccessListener(aVoid -> {
                    statusText.setText("ГОТОВО!");
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        mAuth.signOut();
                        startActivity(new Intent(this, Authorization.class));
                        finish();
                    }, 1500);
                })
                .addOnFailureListener(e -> {
                    statusText.setText(e.getMessage());
                    Log.e(TAG, "Firestore error: " + e.getMessage(), e);
                });
    }

    private String getFirebaseErrorMessage(String message) {
        if (message == null) return "Неизвестная ошибка";
        if (message.contains("email-already-in-use")) return "Email занят";
        if (message.contains("invalid-email")) return "Неверный email";
        if (message.contains("weak-password")) return "Слабый пароль";
        if (message.contains("network")) return "Нет интернета";
        return message;
    }

    private boolean validateInputs() {
        boolean valid = true;

        String name = nameEditText.getText().toString().trim();
        if (TextUtils.isEmpty(name) || name.length() < 2) {
            nameEditText.setError("Имя 2+ символа");
            valid = false;
        }

        String email = emailEditText.getText().toString().trim();
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailEditText.setError("Неверный email");
            valid = false;
        }

        String phone = phoneEditText.getText().toString().trim();
        if (!phone.matches("^\\+[0-9]{11}$")) {
            phoneEditText.setError("+79001234567");
            valid = false;
        }

        String password = passwordEditText.getText().toString();
        String confirm = confirmPasswordEditText.getText().toString();
        if (password.length() < 8) {
            passwordEditText.setError("8+ символов");
            valid = false;
        }
        if (!password.equals(confirm)) {
            confirmPasswordEditText.setError("Не совпадают");
            valid = false;
        }

        if (!valid) showError("Исправьте ошибки");
        return valid;
    }

    private void showError(String message) {
        Snackbar.make(coordinatorLayout, message, Snackbar.LENGTH_LONG)
                .setBackgroundTint(ContextCompat.getColor(this, android.R.color.holo_red_dark))
                .setTextColor(ContextCompat.getColor(this, android.R.color.white))
                .show();
    }

    private void resetUI() {
        registerBtn.setVisibility(View.VISIBLE);
        registerBtn.setEnabled(true);
        verifyEmailBtn.setVisibility(View.GONE);
        statusText.setVisibility(View.GONE);
    }

    private void hideVerificationUI() {
        verifyEmailBtn.setVisibility(View.GONE);
        statusText.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == RC_GOOGLE_SIGN_IN) {
            if (data == null) {
                showError("Вход отменён");
                return;
            }

            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                handleGoogleAccount(account);
            } catch (ApiException e) {
                String errorMsg;
                int statusCode = e.getStatusCode();
                if (statusCode == 10) {
                    errorMsg = "Неверный web_client_id";
                } else if (statusCode == 12500) {
                    errorMsg = "Отменено пользователем";
                } else {
                    errorMsg = "Ошибка Google: " + statusCode;
                }
                showError(errorMsg);
            }
        }
    }
}