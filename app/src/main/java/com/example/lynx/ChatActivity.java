package com.example.lynx;

import static android.content.Intent.getIntent;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.util.Base64;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;

import com.bumptech.glide.Glide;
import androidx.cardview.widget.CardView;

import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatActivity extends AppCompatActivity implements ChatListAdapter.OnChatClickListener {
    private static final String TAG = "ChatActivity";
    private static final int REQ_PICK_IMAGE = 1001;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;

    private LinearLayout chatsListContainer, chatScreenContainer;
    private com.google.firebase.firestore.ListenerRegistration messageListener;

    private TextView emptyChatsText, chatUsername;
    private RecyclerView chatsRecyclerView, messagesRecyclerView;
    private ChatListAdapter chatAdapter;
    private MessageAdapter messageAdapter;
    private ImageView chatBackButton, sendButton, chatUserAvatar, attachButton;
    private EditText messageInput;

    private ArrayList<Message> messages = new ArrayList<>();
    private String currentChatId;
    private Bitmap chatUserBitmap;
    private String otherUserId; // собеседник текущего чата
    private LinearLayout chatHeader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        initFirebase();
        initViews();
        setupRecyclerViews();
        setupClickListeners();

        String targetUserId = getIntent().getStringExtra("targetUserId");
        if (targetUserId != null) {
            Log.d(TAG, "Opening specific chat with targetUserId: " + targetUserId);
            openSpecificChat(targetUserId);
        } else {
            Log.d(TAG, "Loading user chats for user: " + currentUserId);
            loadUserChats();
        }
    }

    private void initFirebase() {
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
            Log.d(TAG, "Current user ID: " + currentUserId);
        } else {
            Toast.makeText(this, "Требуется авторизация", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initViews() {
        chatsListContainer = findViewById(R.id.chatsListContainer);
        chatScreenContainer = findViewById(R.id.chatScreenContainer);
        chatHeader = findViewById(R.id.chatHeader);
        emptyChatsText = findViewById(R.id.emptyChatsText);
        chatsRecyclerView = findViewById(R.id.chatsRecyclerView);
        messagesRecyclerView = findViewById(R.id.messagesRecyclerView);
        chatBackButton = findViewById(R.id.chatBackButton);
        chatUserAvatar = findViewById(R.id.chatUserAvatar);
        chatUsername = findViewById(R.id.chatUsername);
        sendButton = findViewById(R.id.sendButton);
        messageInput = findViewById(R.id.messageInput);
        attachButton = findViewById(R.id.attachButton); // добавлен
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
                if (!outRect.contains((int) ev.getRawX(), (int) ev.getRawY())) {
                    hideKeyboard();
                }
            } else {
                hideKeyboard();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupRecyclerViews() {
        chatAdapter = new ChatListAdapter(this);
        chatAdapter.setCurrentUserId(currentUserId);

        chatsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        chatsRecyclerView.setAdapter(chatAdapter);

        messageAdapter = new MessageAdapter(messages, currentUserId);
        messagesRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        messagesRecyclerView.setAdapter(messageAdapter);
    }

    private void setupClickListeners() {
        chatBackButton.setOnClickListener(v -> showChatsList());
        sendButton.setOnClickListener(v -> sendMessage());
        attachButton.setOnClickListener(v -> pickImage());

        chatHeader.setOnClickListener(v -> {
            if (otherUserId != null && !otherUserId.isEmpty()) {
                Intent intent = new Intent(ChatActivity.this, Profile.class);
                intent.putExtra("userId", otherUserId);
                startActivity(intent);
            }
        });

        messageInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                boolean hasText = s.length() > 0;
                sendButton.setAlpha(hasText ? 1.0f : 0.5f);
                sendButton.setEnabled(hasText);
            }
        });

        chatUserAvatar.setOnClickListener(v -> {
            if (chatUserBitmap != null) {
                showImageFullscreen(chatUserBitmap);
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (messageListener != null) {
            messageListener.remove();
            messageListener = null;
        }
    }

    @Override
    public void onChatClick(Chat chat) {
        Log.d(TAG, "Opening chat: " + chat.chatId + " for user: " + currentUserId);
        currentChatId = chat.chatId;
        chatUsername.setText(chat.name);

        otherUserId = extractOtherUserId(chat.chatId);   // <-- сохраняем в поле

        ensureChatExists(chat);
        ensureChatExistsForCurrentChat("");
        showChatScreen();
        loadUserDataForChat(otherUserId);

        loadMessages();
    }

    private String extractOtherUserId(String chatId) {
        String[] users = chatId.split("_");
        if (users.length == 2) {
            return currentUserId.equals(users[0]) ? users[1] : users[0];
        }
        return "unknown";
    }

    private void loadUserDataForChat(String targetUserId) {
        db.collection("User").document(targetUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        String username = snapshot.getString("username");
                        String imageBase64 = snapshot.getString("image");

                        if (username != null) {
                            chatUsername.setText(username);
                        }
                        loadUserAvatar(targetUserId, imageBase64);
                    }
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
                    new android.graphics.drawable.ColorDrawable(0x66000000)
            );
        }

        imageView.getLayoutParams().width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
        imageView.getLayoutParams().height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;

        imageView.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void openSpecificChat(String targetUserId) {
        otherUserId = targetUserId;
        Log.d(TAG, "Creating specific chat between " + currentUserId + " and " + targetUserId);
        currentChatId = currentUserId.compareTo(targetUserId) < 0
                ? currentUserId + "_" + targetUserId
                : targetUserId + "_" + currentUserId;

        db.collection("User").document(targetUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        String username = snapshot.getString("username");
                        chatUsername.setText(username != null ? username : targetUserId);

                        String imageBase64 = snapshot.getString("image");
                        loadUserAvatar(targetUserId, imageBase64);

                        ensureChatExistsForUsers(targetUserId, username != null ? username : targetUserId);
                        showChatScreen();
                        loadMessages();
                    } else {
                        Log.w(TAG, "Target user not found: " + targetUserId);
                        chatUsername.setText(targetUserId);
                        loadUserAvatar(targetUserId, null);
                        ensureChatExistsForUsers(targetUserId, targetUserId);
                        showChatScreen();
                        loadMessages();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load user data", e);
                    chatUsername.setText(targetUserId);
                    showChatScreen();
                    loadMessages();
                });
    }

    private void loadUserAvatar(String userId, String base64Avatar) {
        Log.d(TAG, "Base64 avatar for user: " + userId);
        Log.d(TAG, "Base64 length: " + (base64Avatar != null ? base64Avatar.length() : 0));

        if (chatUserAvatar == null) return;

        chatUserAvatar.setImageResource(R.drawable.default_profile);
        chatUserBitmap = null;

        if (base64Avatar != null && !base64Avatar.isEmpty()) {
            try {
                String cleanBase64 = base64Avatar;
                if (base64Avatar.contains(",")) {
                    cleanBase64 = base64Avatar.split(",")[1];
                }

                byte[] decodedBytes = Base64.decode(cleanBase64, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(
                        decodedBytes, 0, decodedBytes.length
                );

                if (bitmap != null) {
                    chatUserBitmap = bitmap;
                    Bitmap circle = getCircularBitmap(bitmap.copy(bitmap.getConfig(), true));
                    chatUserAvatar.setImageBitmap(circle);
                    Log.d(TAG, "Base64 avatar LOADED!");
                } else {
                    Log.e(TAG, "Failed to decode Base64");
                }
            } catch (Exception e) {
                Log.e(TAG, "Base64 decode error: " + e.getMessage());
            }
        } else {
            Log.d(TAG, "No Base64 avatar - using default");
        }
    }

    private Bitmap getCircularBitmap(Bitmap bitmap) {
        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);

        Paint paint = new Paint();
        Rect srcRect = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
        Rect dstRect = new Rect(0, 0, size, size);

        canvas.drawARGB(0, 0, 0, 0);
        paint.setAntiAlias(true);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint);

        bitmap.recycle();
        return output;
    }

    private void ensureChatExists(Chat chat) {
        Log.d(TAG, "Ensuring chat exists: " + chat.chatId);
        Map<String, Object> chatData = new HashMap<>();
        chatData.put("chatId", chat.chatId);
        chatData.put("name", chat.name);
        chatData.put("participants", Arrays.asList(currentUserId, "other_user"));
        chatData.put("chatType", chat.chatType);

        db.collection("chats").document(chat.chatId)
                .set(chatData, SetOptions.merge())
                .addOnSuccessListener(a -> Log.d(TAG, "Chat ensured: " + chat.chatId))
                .addOnFailureListener(e -> Log.e(TAG, "Chat ensure failed", e));
    }

    private void ensureChatExistsForUsers(String targetUserId, String targetUsername) {
        Log.d(TAG, "Ensuring chat exists for users: " + currentUserId + " - " + targetUserId);
        Map<String, Object> chatData = new HashMap<>();
        chatData.put("chatId", currentChatId);
        chatData.put("name", targetUsername);
        chatData.put("participants", Arrays.asList(currentUserId, targetUserId));
        chatData.put("chatType", "private");

        db.collection("chats").document(currentChatId)
                .set(chatData, SetOptions.merge())
                .addOnSuccessListener(a -> Log.d(TAG, "Specific chat ensured: " + currentChatId))
                .addOnFailureListener(e -> Log.e(TAG, "Specific chat ensure failed", e));
    }

    private void showChatsList() {
        chatsListContainer.setVisibility(View.VISIBLE);
        chatScreenContainer.setVisibility(View.GONE);
    }

    private void showChatScreen() {
        chatsListContainer.setVisibility(View.GONE);
        chatScreenContainer.setVisibility(View.VISIBLE);
    }

    private void loadUserChats() {
        Log.d(TAG, "Loading chats for user: " + currentUserId);
        db.collection("chats")
                .whereArrayContains("participants", currentUserId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Chat load error", error);
                        Toast.makeText(this, "Ошибка чатов: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    ArrayList<Chat> chatsList = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentChange change : snapshots.getDocumentChanges()) {
                            if (change.getType() == DocumentChange.Type.ADDED ||
                                    change.getType() == DocumentChange.Type.MODIFIED) {
                                Chat chat = change.getDocument().toObject(Chat.class);
                                if (chat != null) {
                                    chatsList.add(chat);
                                }
                            }
                        }
                    }

                    Log.d(TAG, "Loaded " + chatsList.size() + " chats");
                    chatAdapter.updateChats(chatsList);

                    if (chatsList.isEmpty()) {
                        emptyChatsText.setVisibility(View.VISIBLE);
                        chatsRecyclerView.setVisibility(View.GONE);
                    } else {
                        emptyChatsText.setVisibility(View.GONE);
                        chatsRecyclerView.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void loadMessages() {
        if (currentChatId == null) {
            Log.w(TAG, "Cannot load messages: currentChatId is null");
            return;
        }

        if (messageListener != null) {
            messageListener.remove();
        }

        Log.d(TAG, "Loading messages for: " + currentChatId);

        messageListener = db.collection("messages")
                .whereEqualTo("chatId", currentChatId)
                .orderBy("sentAt")
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Messages error", error);
                        return;
                    }

                    if (snapshots == null || snapshots.isEmpty()) {
                        Log.d(TAG, "No messages");
                        messages.clear();
                        messageAdapter.notifyDataSetChanged();
                        return;
                    }

                    List<Message> snapshotMessages = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        Message message = doc.toObject(Message.class);
                        if (message != null && (message.text != null || message.imageBase64 != null)) {
                            snapshotMessages.add(message);
                        }
                    }

                    messages.clear();
                    messages.addAll(snapshotMessages);

                    for (int i = messages.size() - 1; i >= 0; i--) {
                        if (messages.get(i).messageId != null && messages.get(i).messageId.startsWith("temp_")) {
                            messages.remove(i);
                        }
                    }
                    messageAdapter.notifyDataSetChanged();

                    Log.d(TAG, "Updated " + messages.size() + " messages");

                    markMessagesAsRead();

                    if (!messages.isEmpty() && messagesRecyclerView != null) {
                        new Handler(Looper.getMainLooper()).postDelayed(() -> {
                            if (messagesRecyclerView != null) {
                                messagesRecyclerView.scrollToPosition(messages.size() - 1);
                            }
                        }, 200);
                    }
                });
    }

    private void markMessagesAsRead() {
        for (Message msg : messages) {
            if (!msg.senderId.equals(currentUserId) &&
                    msg.readBy != null && !msg.readBy.contains(currentUserId)) {

                Map<String, Object> readUpdate = new HashMap<>();
                readUpdate.put("readBy", FieldValue.arrayUnion(currentUserId));

                db.collection("messages")
                        .whereEqualTo("chatId", currentChatId)
                        .whereEqualTo("sentAt", msg.sentAt)
                        .whereEqualTo("senderId", msg.senderId)
                        .get()
                        .addOnSuccessListener(querySnapshot -> {
                            if (!querySnapshot.isEmpty()) {
                                DocumentSnapshot doc = querySnapshot.getDocuments().get(0);
                                doc.getReference().update("readBy", FieldValue.arrayUnion(currentUserId))
                                        .addOnSuccessListener(a -> Log.d(TAG, "Marked as read"));
                            }
                        });
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messageListener != null) {
            messageListener.remove();
        }
    }

    private void sendMessage() {
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty() || currentChatId == null) return;

        Log.d(TAG, "Multi-user send: " + text + " to chat: " + currentChatId);

        String tempId = "temp_" + System.currentTimeMillis();
        Message localMessage = new Message(tempId, currentChatId, currentUserId, text);
        localMessage.status = "sent";
        localMessage.readBy = new ArrayList<>();
        messages.add(localMessage);
        messageAdapter.notifyItemInserted(messages.size() - 1);
        messagesRecyclerView.scrollToPosition(messages.size() - 1);

        messageInput.setText("");

        ensureChatExistsForCurrentChat(text);

        Map<String, Object> messageData = new HashMap<>();
        messageData.put("chatId", currentChatId);
        messageData.put("senderId", currentUserId);
        messageData.put("text", text);
        messageData.put("imageBase64", null);
        messageData.put("sentAt", Timestamp.now());
        messageData.put("status", "sent");
        messageData.put("readBy", new ArrayList<>());

        db.collection("messages")
                .add(messageData)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "Message saved globally: " + docRef.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed", e);
                    for (int i = messages.size() - 1; i >= 0; i--) {
                        if (messages.get(i).messageId.startsWith("temp_")) {
                            messages.remove(i);
                            messageAdapter.notifyItemRemoved(i);
                            break;
                        }
                    }
                    messageInput.setText(text);
                });
    }

    private void pickImage() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(intent, REQ_PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            android.net.Uri imageUri = data.getData();
            sendImageMessage(imageUri);
        }
    }

    private void sendImageMessage(android.net.Uri imageUri) {
        if (currentChatId == null || imageUri == null) return;

        try {
            Bitmap bitmap = android.provider.MediaStore.Images.Media
                    .getBitmap(getContentResolver(), imageUri);

            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
            byte[] bytes = baos.toByteArray();
            String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);

            String tempId = "temp_img_" + System.currentTimeMillis();
            Message localMessage = new Message(tempId, currentChatId, currentUserId, null);
            localMessage.imageBase64 = base64;
            localMessage.status = "sent";
            localMessage.readBy = new ArrayList<>();

            messages.add(localMessage);
            messageAdapter.notifyItemInserted(messages.size() - 1);
            messagesRecyclerView.scrollToPosition(messages.size() - 1);

            ensureChatExistsForCurrentChat("[фото]");

            Map<String, Object> messageData = new HashMap<>();
            messageData.put("chatId", currentChatId);
            messageData.put("senderId", currentUserId);
            messageData.put("text", null);
            messageData.put("imageBase64", base64);
            messageData.put("sentAt", Timestamp.now());
            messageData.put("status", "sent");
            messageData.put("readBy", new ArrayList<>());

            db.collection("messages")
                    .add(messageData)
                    .addOnSuccessListener(docRef -> {
                        Log.d(TAG, "Image message saved: " + docRef.getId());
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to send image", e);
                        Toast.makeText(this, "Ошибка отправки фото", Toast.LENGTH_SHORT).show();
                    });

        } catch (Exception e) {
            Log.e(TAG, "sendImageMessage error", e);
            Toast.makeText(this, "Не удалось прочитать фото", Toast.LENGTH_SHORT).show();
        }
    }

    private void ensureChatExistsForCurrentChat(String lastMessageText) {
        Log.d(TAG, "Ensuring chat exists for: " + currentChatId);

        String[] participants = currentChatId.split("_");
        if (participants.length != 2) {
            Log.w(TAG, "Invalid chatId format: " + currentChatId);
            return;
        }

        String otherUserId = currentUserId.equals(participants[0]) ? participants[1] : participants[0];

        Map<String, Object> chatData = new HashMap<>();
        chatData.put("chatId", currentChatId);
        chatData.put("participants", Arrays.asList(currentUserId, otherUserId));
        chatData.put("lastMessage", lastMessageText);
        chatData.put("lastMessageTime", Timestamp.now());
        chatData.put("chatType", "private");

        db.collection("chats").document(currentChatId)
                .set(chatData, SetOptions.merge())
                .addOnSuccessListener(a -> Log.d(TAG, "Chat updated for both users: " + currentChatId))
                .addOnFailureListener(e -> Log.e(TAG, "Chat setup failed", e));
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