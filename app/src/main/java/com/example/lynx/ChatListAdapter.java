package com.example.lynx;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatListAdapter extends RecyclerView.Adapter<ChatListAdapter.ChatViewHolder> {
    private List<Chat> chats = new ArrayList<>();
    private OnChatClickListener listener;
    private Context context;
    private FirebaseFirestore db;
    private String currentUserId;

    public interface OnChatClickListener {
        void onChatClick(Chat chat);
    }

    public ChatListAdapter(ChatListAdapter.OnChatClickListener listener) {
        this.listener = listener;
        this.db = FirebaseFirestore.getInstance();
    }

    public void setCurrentUserId(String userId) {
        this.currentUserId = userId;
    }

    public void updateChats(List<Chat> newChats) {
        chats.clear();
        chats.addAll(newChats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        context = parent.getContext();
        View view = LayoutInflater.from(context).inflate(R.layout.chat_item, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        Chat chat = chats.get(position);
        holder.bind(chat, listener);
    }

    @Override
    public int getItemCount() {
        return chats.size();
    }

    class ChatViewHolder extends RecyclerView.ViewHolder {
        ImageView chatAvatar;
        TextView chatUsername, lastMessage, chatTime;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            chatAvatar = itemView.findViewById(R.id.chatAvatar);
            chatUsername = itemView.findViewById(R.id.chatUsername);
            lastMessage = itemView.findViewById(R.id.lastMessage);
            chatTime = itemView.findViewById(R.id.chatTime);
        }

        public void bind(Chat chat, OnChatClickListener listener) {
            chatUsername.setText(chat.name != null ? chat.name : "Чат");
            lastMessage.setText(chat.lastMessage != null ? chat.lastMessage : "Начните диалог");

            if (chat.lastMessageTime != null) {
                chatTime.setText(formatTime(chat.lastMessageTime));
            }

            String targetUserId = getFirstOtherParticipant(chat);
            if (targetUserId != null && currentUserId != null) {
                loadUserAvatar(chatAvatar, targetUserId);
            } else {
                chatAvatar.setImageResource(R.drawable.default_profile);
            }

            itemView.setOnClickListener(v -> {
                if (listener != null && chat != null) {
                    listener.onChatClick(chat);
                }
            });
        }


        private String getFirstOtherParticipant(Chat chat) {
            if (chat.participants == null || chat.participants.size() <= 1 || currentUserId == null)
                return null;

            for (String userId : chat.participants) {
                if (!userId.equals(currentUserId)) {
                    return userId;
                }
            }
            return null;
        }

        private void loadUserAvatar(ImageView imageView, String userId) {
            imageView.setImageResource(R.drawable.default_profile);

            db.collection("User").document(userId).get()
                    .addOnSuccessListener(snapshot -> {
                        if (snapshot.exists()) {
                            String imageBase64 = snapshot.getString("image");
                            setAvatarImage(imageView, imageBase64);
                        }
                    })
                    .addOnFailureListener(e -> Log.e("ChatAdapter", "Avatar load failed: " + userId));
        }

        private void setAvatarImage(ImageView imageView, String base64Image) {
            if (base64Image == null || base64Image.isEmpty()) return;

            try {
                String cleanBase64 = base64Image.contains(",") ? base64Image.split(",")[1] : base64Image;
                byte[] decodedBytes = Base64.decode(cleanBase64, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);

                if (bitmap != null) {
                    imageView.setImageBitmap(getCircularBitmap(bitmap));
                }
            } catch (Exception e) {
                Log.e("ChatAdapter", "Decode error: " + e.getMessage());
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

        private String formatTime(Timestamp timestamp) {
            try {
                Date date = timestamp.toDate();
                return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
            } catch (Exception e) {
                return "10:30";
            }
        }
    }
}
