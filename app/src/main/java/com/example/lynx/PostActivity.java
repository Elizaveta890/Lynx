package com.example.lynx;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class PostActivity extends AppCompatActivity {

    private static final int REQ_CAMERA = 1001;
    private static final int REQ_GALLERY = 1002;
    private static final int REQ_EDIT_IMAGE = 2001;

    private static final int MAX_IMAGES_PER_POST = 30;

    private EditText postEditText;
    private LinearLayout imagesContainer;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private final List<Bitmap> selectedBitmaps = new ArrayList<>();
    private final List<Uri> selectedUris = new ArrayList<>();
    private int editingIndex = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_post);

        initFirebase();
        initViews();
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
    }

    private void initViews() {
        postEditText = findViewById(R.id.postEditText);
        imagesContainer = findViewById(R.id.imagesContainer);

        ImageView btnCamera = findViewById(R.id.btnCamera);
        ImageView btnGallery = findViewById(R.id.btnGallery);
        Button btnPublish = findViewById(R.id.btnPublish);
        ImageView btnClose = findViewById(R.id.btnClose);

        btnCamera.setOnClickListener(v -> openCamera());
        btnGallery.setOnClickListener(v -> openGallery());
        btnPublish.setOnClickListener(v -> publishPost());
        btnClose.setOnClickListener(v -> finish());
    }

    // Скрытие клавиатуры при тапе мимо EditText
    private void hideKeyboard() {
        View currentFocus = getCurrentFocus();
        if (currentFocus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(currentFocus.getWindowToken(), 0);
            }
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            View v = getCurrentFocus();
            if (v instanceof EditText) {
                Rect outRect = new Rect();
                v.getGlobalVisibleRect(outRect);
                if (!outRect.contains((int) ev.getRawX(), (int) ev.getRawY())) {
                    hideKeyboard();
                }
            } else {
                hideKeyboard();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQ_CAMERA);
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(intent, "Выберите изображения"), REQ_GALLERY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK) return;

        if (requestCode == REQ_GALLERY && data != null) {
            // выбор из галереи
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count && selectedBitmaps.size() < MAX_IMAGES_PER_POST; i++) {
                    Uri uri = data.getClipData().getItemAt(i).getUri();
                    try {
                        Bitmap bitmap = MediaStore.Images.Media
                                .getBitmap(getContentResolver(), uri);
                        addImagePreview(bitmap, uri);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            } else if (data.getData() != null) {
                Uri uri = data.getData();
                try {
                    Bitmap bitmap = MediaStore.Images.Media
                            .getBitmap(getContentResolver(), uri);
                    addImagePreview(bitmap, uri);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        } else if (requestCode == REQ_EDIT_IMAGE && editingIndex >= 0) {
            // возврат из внешнего редактора
            try {
                Uri uri = selectedUris.get(editingIndex);
                Bitmap edited = MediaStore.Images.Media
                        .getBitmap(getContentResolver(), uri);

                selectedBitmaps.set(editingIndex, edited);
                redrawPreviews();
            } catch (IOException e) {
                e.printStackTrace();
            } finally {
                editingIndex = -1;
            }
        }
    }

    private void addImagePreview(Bitmap bitmap, Uri uri) {
        if (bitmap == null || uri == null) return;
        if (selectedBitmaps.size() >= MAX_IMAGES_PER_POST) {
            Snackbar.make(postEditText,
                    "Можно добавить не более 30 изображений", Snackbar.LENGTH_LONG).show();
            return;
        }
        selectedBitmaps.add(bitmap);
        selectedUris.add(uri);
        redrawPreviews();
    }

    private void redrawPreviews() {
        imagesContainer.removeAllViews();

        for (int i = 0; i < selectedBitmaps.size(); i++) {
            Bitmap bmp = selectedBitmaps.get(i);

            // Корневой контейнер для одной превьюшки
            FrameLayout frame = new FrameLayout(this);
            LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                    200, 200
            );
            frameParams.setMargins(8, 0, 8, 0);
            frame.setLayoutParams(frameParams);

            // Сама картинка
            ImageView imageView = new ImageView(this);
            FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            );
            imageView.setLayoutParams(imageParams);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setImageBitmap(bmp);

            // Крестик удаления в правом верхнем углу
            ImageView closeView = new ImageView(this);
            int closeSize = (int) (24 * getResources().getDisplayMetrics().density);
            FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
                    closeSize,
                    closeSize
            );
            closeParams.gravity = Gravity.TOP | Gravity.END;
            closeParams.setMargins(0, 4, 4, 0);
            closeView.setLayoutParams(closeParams);
            closeView.setImageResource(R.drawable.ic_close);
            closeView.setBackgroundResource(R.drawable.bg_close_round);
            closeView.setPadding(6, 6, 6, 6);

            final int index = i;

            // Тап по картинке — редактирование
            imageView.setOnClickListener(v -> openImageEditor(index));

            // Тап по крестику — удаление
            closeView.setOnClickListener(v -> {
                selectedBitmaps.remove(index);
                selectedUris.remove(index);
                redrawPreviews();
            });

            frame.addView(imageView);
            frame.addView(closeView);
            imagesContainer.addView(frame);
        }
    }

    private void openImageEditor(int index) {
        if (index < 0 || index >= selectedUris.size()) return;

        Uri uri = selectedUris.get(index);
        editingIndex = index;

        Intent editIntent = new Intent(Intent.ACTION_EDIT);
        editIntent.setDataAndType(uri, "image/*");
        editIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivityForResult(
                Intent.createChooser(editIntent, "Редактировать изображение"),
                REQ_EDIT_IMAGE
        );
    }

    private void publishPost() {
        String text = postEditText.getText().toString().trim();

        if (TextUtils.isEmpty(text) && selectedBitmaps.isEmpty()) {
            Snackbar.make(postEditText,
                    "Добавьте текст или изображение", Snackbar.LENGTH_LONG).show();
            return;
        }

        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            Snackbar.make(postEditText,
                    "Ошибка: пользователь не авторизован", Snackbar.LENGTH_LONG).show();
            return;
        }

        String postId = db.collection("Post").document().getId();

        Post post = new Post(postId, user.getUid());
        post.text = text;
        post.createdAt = com.google.firebase.Timestamp.now();
        post.updatedAt = post.createdAt;
        post.isPublished = true;
        post.visibility = true;

        db.collection("Post").document(postId).set(post)
                .addOnSuccessListener(unused -> {
                    if (selectedBitmaps.isEmpty()) {
                        Snackbar.make(postEditText,
                                "Пост опубликован", Snackbar.LENGTH_LONG).show();
                    } else {
                        saveAllImagesForPost(postId);
                    }
                })
                .addOnFailureListener(e -> {
                    Snackbar.make(postEditText,
                            "Ошибка сохранения поста: " + e.getMessage(),
                            Snackbar.LENGTH_LONG).show();
                });
    }

    private void saveAllImagesForPost(String postId) {
        int count = Math.min(selectedBitmaps.size(), MAX_IMAGES_PER_POST);
        if (count == 0) {
            Snackbar.make(postEditText,
                    "Пост опубликован", Snackbar.LENGTH_LONG).show();
            return;
        }

        final int totalToSave = count;
        final int[] savedCount = {0};
        final int[] failedCount = {0};

        for (int i = 0; i < count; i++) {
            Bitmap bitmap = selectedBitmaps.get(i);
            String base64 = bitmapToBase64(bitmap);
            if (base64 == null) {
                failedCount[0]++;
                continue;
            }

            String imageId = db.collection("Image").document().getId();
            Image image = new Image(imageId, base64);
            image.postId = postId;

            db.collection("Image").document(imageId).set(image)
                    .addOnSuccessListener(u -> {
                        savedCount[0]++;
                        if (savedCount[0] + failedCount[0] == totalToSave) {
                            Snackbar.make(postEditText,
                                    "Пост опубликован. Сохранено изображений: " + savedCount[0],
                                    Snackbar.LENGTH_LONG).show();
                        }
                    })
                    .addOnFailureListener(e -> {
                        failedCount[0]++;
                        if (savedCount[0] + failedCount[0] == totalToSave) {
                            Snackbar.make(postEditText,
                                    "Пост опубликован. Ошибок при сохранении изображений: " + failedCount[0],
                                    Snackbar.LENGTH_LONG).show();
                        }
                    });
        }
    }

    private String bitmapToBase64(Bitmap bitmap) {
        if (bitmap == null) return null;

        int targetWidth = 600;
        int targetHeight = bitmap.getHeight() * targetWidth / bitmap.getWidth();
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true);

        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, 100, baos);
        byte[] bytes = baos.toByteArray();
        return android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT);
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