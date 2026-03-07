package com.example.lynx;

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

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;

class LikesUsersAdapter extends RecyclerView.Adapter<LikesUsersAdapter.UserViewHolder> {
    private final List<String> userIds;  // храним userId
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    interface OnUserClickListener {
        void onUserClick(String userId);
    }

    private final OnUserClickListener listener;

    LikesUsersAdapter(List<String> userIds, OnUserClickListener listener) {
        this.userIds = userIds;
        this.listener = listener;
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_like_user, parent, false);
        return new UserViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        String userId = userIds.get(position);

        holder.profileImage.setImageResource(R.drawable.default_profile);
        holder.usernameText.setText(userId);

        db.collection("User").document(userId).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) return;

                    String username = snapshot.getString("username");
                    String imageBase64 = snapshot.getString("image");

                    if (username != null && !username.isEmpty()) {
                        holder.usernameText.setText("@" + username);
                    } else {
                        holder.usernameText.setText(userId);
                    }

                    if (imageBase64 != null && !imageBase64.isEmpty()) {
                        setAvatarImage(holder.profileImage, imageBase64);
                    }
                })
                .addOnFailureListener(e ->
                        Log.e("LikesUsersAdapter", "Avatar load failed: " + userId, e)
                );

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onUserClick(userId);
            }
        });
    }

    @Override
    public int getItemCount() {
        return userIds.size();
    }

    static class UserViewHolder extends RecyclerView.ViewHolder {
        ImageView profileImage;
        TextView usernameText;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            profileImage = itemView.findViewById(R.id.profileImage);
            usernameText = itemView.findViewById(R.id.usernameText);
        }
    }


    private void setAvatarImage(ImageView imageView, String base64Image) {
        if (base64Image == null || base64Image.isEmpty()) return;

        try {
            String cleanBase64 = base64Image.contains(",")
                    ? base64Image.split(",")[1]
                    : base64Image;
            byte[] decodedBytes = Base64.decode(cleanBase64, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);

            if (bitmap != null) {
                imageView.setImageBitmap(getCircularBitmap(bitmap));
            }
        } catch (Exception e) {
            Log.e("LikesUsersAdapter", "Decode error: " + e.getMessage());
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
}