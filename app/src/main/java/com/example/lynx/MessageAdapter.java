package com.example.lynx;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {
    private final List<Message> messages;
    private final String currentUserId;

    public MessageAdapter(List<Message> messages, String currentUserId) {
        this.messages = messages;
        this.currentUserId = currentUserId;
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.message_item, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        Message message = messages.get(position);
        if (message == null) return;

        boolean hasText = message.text != null && !message.text.isEmpty();
        boolean hasImage = message.imageBase64 != null && !message.imageBase64.isEmpty();
        if (!hasText && !hasImage) return; // совсем пустые сообщения игнорируем

        boolean isOwn = currentUserId != null && currentUserId.equals(message.senderId);

        if (isOwn) {
            if (holder.ownMessageContainer != null) holder.ownMessageContainer.setVisibility(View.VISIBLE);
            if (holder.otherMessageContainer != null) holder.otherMessageContainer.setVisibility(View.GONE);

            // текст
            if (hasText) {
                holder.ownMessageText.setVisibility(View.VISIBLE);
                holder.ownMessageText.setText(message.text);
            } else {
                holder.ownMessageText.setVisibility(View.GONE);
            }

            // картинка
            if (hasImage) {
                holder.ownMessageImage.setVisibility(View.VISIBLE);
                Bitmap bmp = base64ToBitmap(message.imageBase64);
                if (bmp != null) {
                    holder.ownMessageImage.setImageBitmap(bmp);
                } else {
                    holder.ownMessageImage.setVisibility(View.GONE);
                }
            } else {
                holder.ownMessageImage.setVisibility(View.GONE);
            }

            holder.ownMessageTime.setText(formatTime(message.sentAt));
            holder.updateCheckmarks(message, currentUserId);

        } else {
            if (holder.ownMessageContainer != null) holder.ownMessageContainer.setVisibility(View.GONE);
            if (holder.otherMessageContainer != null) holder.otherMessageContainer.setVisibility(View.VISIBLE);

            // текст
            if (hasText) {
                holder.otherMessageText.setVisibility(View.VISIBLE);
                holder.otherMessageText.setText(message.text);
            } else {
                holder.otherMessageText.setVisibility(View.GONE);
            }

            // картинка
            if (hasImage) {
                holder.otherMessageImage.setVisibility(View.VISIBLE);
                Bitmap bmp = base64ToBitmap(message.imageBase64);
                if (bmp != null) {
                    holder.otherMessageImage.setImageBitmap(bmp);
                } else {
                    holder.otherMessageImage.setVisibility(View.GONE);
                }
            } else {
                holder.otherMessageImage.setVisibility(View.GONE);
            }

            holder.otherMessageTime.setText(formatTime(message.sentAt));
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    private String formatTime(Timestamp timestamp) {
        if (timestamp == null) return "--:--";
        try {
            Date date = timestamp.toDate();
            return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
        } catch (Exception e) {
            return "--:--";
        }
    }

    private Bitmap base64ToBitmap(String base64Image) {
        try {
            byte[] decodedBytes = Base64.decode(base64Image, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    class MessageViewHolder extends RecyclerView.ViewHolder {
        LinearLayout ownMessageContainer, otherMessageContainer;
        TextView ownMessageText, otherMessageText, ownMessageTime, otherMessageTime;
        ImageView messageStatus1, messageStatus2;
        ImageView ownMessageImage, otherMessageImage;

        MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            ownMessageContainer = itemView.findViewById(R.id.ownMessageContainer);
            otherMessageContainer = itemView.findViewById(R.id.otherMessageContainer);

            ownMessageText = itemView.findViewById(R.id.ownMessageText);
            otherMessageText = itemView.findViewById(R.id.otherMessageText);

            ownMessageTime = itemView.findViewById(R.id.ownMessageTime);
            otherMessageTime = itemView.findViewById(R.id.otherMessageTime);

            messageStatus1 = itemView.findViewById(R.id.messageStatus1);
            messageStatus2 = itemView.findViewById(R.id.messageStatus2);

            ownMessageImage = itemView.findViewById(R.id.ownMessageImage);
            otherMessageImage = itemView.findViewById(R.id.otherMessageImage);
        }

        void updateCheckmarks(Message message, String currentUserId) {
            if (!currentUserId.equals(message.senderId)) return;

            if (messageStatus1 != null) {
                messageStatus1.setVisibility(View.VISIBLE);

                if (message.readBy == null || message.readBy.isEmpty()) {
                    // 1 серая галочка = отправлено
                    messageStatus1.setColorFilter(Color.parseColor("#CCCCCC"));
                    if (messageStatus2 != null) messageStatus2.setVisibility(View.GONE);
                } else {
                    // 2 синие галочки = прочитано другим
                    messageStatus1.setColorFilter(Color.parseColor("#4FC3F7"));
                    if (messageStatus2 != null) {
                        messageStatus2.setVisibility(View.VISIBLE);
                        messageStatus2.setColorFilter(Color.parseColor("#4FC3F7"));
                    }
                }
            }
        }
    }
}