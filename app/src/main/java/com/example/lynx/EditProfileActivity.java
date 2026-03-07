package com.example.lynx;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Patterns;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

public class EditProfileActivity extends AppCompatActivity {
    private ShapeableImageView profilePhotoPreview;
    private TextInputEditText usernameEdit, emailEdit, aboutEdit;
    private Button changePhotoBtn, saveButton, cancelButton;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;
    private String selectedImageBase64;
    private String originalEmail;
    private ActivityResultLauncher<Intent> galleryLauncher;

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9]{3,20}$");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        initFirebase();
        initViews();
        setupGalleryLauncher();
        loadCurrentData();
        setupClickListeners();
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
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }
    }

    private void initViews() {
        profilePhotoPreview = (ShapeableImageView) findViewById(R.id.profileImage);
        usernameEdit = findViewById(R.id.usernameEdit);
        emailEdit = findViewById(R.id.emailEdit);
        aboutEdit = findViewById(R.id.aboutEdit);
        changePhotoBtn = findViewById(R.id.changePhotoBtn);
        saveButton = findViewById(R.id.saveButton);
        cancelButton = findViewById(R.id.cancelButton);
    }


    private void setupGalleryLauncher() {
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        profilePhotoPreview.setImageURI(imageUri);
                        selectedImageBase64 = uriToBase64(imageUri);
                    }
                }
        );
    }

    private String uriToBase64(Uri uri) {
        try {
            Bitmap original = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);

            int maxSize = 600;
            int width = original.getWidth();
            int height = original.getHeight();

            float scale = 1f;
            if (width > height && width > maxSize) {
                scale = (float) maxSize / width;
            } else if (height >= width && height > maxSize) {
                scale = (float) maxSize / height;
            }

            int newW = Math.round(width * scale);
            int newH = Math.round(height * scale);

            Bitmap scaled = Bitmap.createScaledBitmap(original, newW, newH, true);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos);
            return Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT);
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка обработки фото", Toast.LENGTH_SHORT).show();
            return null;
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryLauncher.launch(intent);
    }

    private void loadCurrentData() {
        if (currentUserId == null) return;

        db.collection("User").document(currentUserId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String username = documentSnapshot.getString("username");
                        originalEmail = documentSnapshot.getString("email"); // ✅ Сохраняем
                        String about = documentSnapshot.getString("about");

                        if (username != null) usernameEdit.setText(username);
                        if (originalEmail != null) emailEdit.setText(originalEmail);
                        if (about != null) aboutEdit.setText(about);

                        String imageBase64 = documentSnapshot.getString("image");
                        if (imageBase64 != null && !imageBase64.isEmpty()) {
                            byte[] imageBytes = Base64.decode(imageBase64, Base64.DEFAULT);
                            Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                            profilePhotoPreview.setImageBitmap(bitmap);
                        }
                    }
                });
    }

    private void setupClickListeners() {
        changePhotoBtn.setOnClickListener(v -> openGallery());
        saveButton.setOnClickListener(v -> validateAndSaveProfile());
        cancelButton.setOnClickListener(v -> finish());
    }

    private void validateAndSaveProfile() {
        String newUsername = Objects.requireNonNull(usernameEdit.getText()).toString().trim().toLowerCase();
        String newEmail = Objects.requireNonNull(emailEdit.getText()).toString().trim();
        String newAbout = Objects.requireNonNull(aboutEdit.getText()).toString().trim();

        // ПРОВЕРКА USERNAME
        if (!USERNAME_PATTERN.matcher(newUsername).matches()) {
            usernameEdit.setError("Только маленькие буквы и цифры (3-20 символов)");
            usernameEdit.requestFocus();
            return;
        }

        // ПРОВЕРКА EMAIL
        if (!Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            emailEdit.setError("Неверный формат email");
            emailEdit.requestFocus();
            return;
        }

        // ПРОВЕРКА УНИКАЛЬНОСТИ USERNAME (кроме своего)
        checkUsernameUniqueness(newUsername);
    }

    private void checkUsernameUniqueness(String newUsername) {
        db.collection("User")
                .whereEqualTo("username", newUsername)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        boolean usernameExists = !task.getResult().isEmpty();
                        if (usernameExists) {
                            // Проверяем, не свой ли это username
                            db.collection("User").document(currentUserId).get()
                                    .addOnSuccessListener(document -> {
                                        String currentUsername = document.getString("username");
                                        if (!newUsername.equals(currentUsername)) {
                                            usernameEdit.setError("Имя '" + newUsername + "' уже занято");
                                            usernameEdit.requestFocus();
                                        } else {
                                            saveProfile(newUsername);
                                        }
                                    });
                        } else {
                            saveProfile(newUsername);
                        }
                    } else {
                        Toast.makeText(this, "Ошибка проверки имени", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveProfile(String validatedUsername) {
        saveButton.setEnabled(false);
        saveButton.setText("Сохраняем...");

        String newEmail = Objects.requireNonNull(emailEdit.getText()).toString().trim();
        String newAbout = Objects.requireNonNull(aboutEdit.getText()).toString().trim();

        Map<String, Object> updates = new HashMap<>();
        updates.put("username", validatedUsername);
        updates.put("about", newAbout);

        // Если фото изменено - сохраняем
        if (selectedImageBase64 != null) {
            updates.put("image", selectedImageBase64);
        }

        // Если email ИЗМЕНИЛСЯ - отправляем верификацию
        if (!newEmail.equals(originalEmail) && !originalEmail.isEmpty()) {
            handleEmailChange(validatedUsername, newEmail, newAbout, updates);
        } else {
            // Email не изменился - просто сохраняем
            updates.put("email", newEmail);
            updates.put("updatedAt", Timestamp.now());
            performFirestoreUpdate(updates);
        }
    }

    private void handleEmailChange(String username, String newEmail, String about, Map<String, Object> updates) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            user.updateEmail(newEmail)
                    .addOnSuccessListener(aVoid -> {
                        // Отправляем письмо верификации на новый email
                        user.sendEmailVerification()
                                .addOnSuccessListener(aVoid2 -> {
                                    Toast.makeText(this,
                                            "Email изменен! Проверьте письмо для верификации",
                                            Toast.LENGTH_LONG).show();

                                    // ВОЗВРАЩАЕМ СТАРЫЙ EMAIL если не верифицирован
                                    updates.put("email", originalEmail); // Оставляем старый
                                    updates.put("pendingEmail", newEmail); // Сохраняем новый как pending
                                    updates.put("username", username);
                                    updates.put("about", about);
                                    updates.put("updatedAt", Timestamp.now());
                                    performFirestoreUpdate(updates);
                                })
                                .addOnFailureListener(e -> {
                                    Toast.makeText(this, "Ошибка отправки письма: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                    updates.put("email", originalEmail);
                                    performFirestoreUpdate(updates);
                                });
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "Ошибка смены email: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        saveButton.setEnabled(true);
                        saveButton.setText("Сохранить");
                    });
        }
    }

    private void performFirestoreUpdate(Map<String, Object> updates) {
        db.collection("User").document(currentUserId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Профиль обновлен!", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    saveButton.setEnabled(true);
                    saveButton.setText("Сохранить");
                });
    }
}
