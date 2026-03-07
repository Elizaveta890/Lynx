package com.example.lynx;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfilePostsAdapter extends RecyclerView.Adapter<ProfilePostsAdapter.PostViewHolder> {

    private final List<Post> posts;
    private final SimpleDateFormat sdf =
            new SimpleDateFormat("dd MMM HH:mm", new Locale("ru"));

    public interface ImageLoader {
        Bitmap base64ToBitmap(String base64);
    }

    private final ImageLoader imageLoader;
    private final FirebaseFirestore db;

    public ProfilePostsAdapter(List<Post> posts, ImageLoader imageLoader) {
        this.posts = posts;
        this.imageLoader = imageLoader;
        this.db = FirebaseFirestore.getInstance();
    }

    public void updatePosts(List<Post> newPosts) {
        posts.clear();
        posts.addAll(newPosts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_post_profile, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        holder.bind(posts.get(position), db, imageLoader, sdf);
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    static class PostViewHolder extends RecyclerView.ViewHolder {
        TextView postText, postDate, postAuthorUsername;
        TextView imageCounter;
        ViewPager2 imagesPager;
        ImageView btnLike, btnComment, btnRepost, btnSave, btnMenu;
        ShapeableImageView postAuthorAvatar;
        LinearLayout imageDotsContainer;
        private static final int MAX_DOTS = 7;
        private int pagesCount = 0;
        View imagesBlock;
        TextView likesCountText, commentsCountText, repostsCountText, savesCountText;


        public PostViewHolder(@NonNull View itemView) {
            super(itemView);
            imagesPager = itemView.findViewById(R.id.postImagesPager);
            imageCounter = itemView.findViewById(R.id.imageCounter);
            postText = itemView.findViewById(R.id.postText);
            postDate = itemView.findViewById(R.id.postDate);
            btnLike = itemView.findViewById(R.id.btnLike);
            btnComment = itemView.findViewById(R.id.btnComment);
            btnRepost = itemView.findViewById(R.id.btnRepost);
            btnSave = itemView.findViewById(R.id.btnSave);
            btnMenu = itemView.findViewById(R.id.btnMenu);
            postAuthorAvatar = itemView.findViewById(R.id.postAuthorAvatar);
            postAuthorUsername = itemView.findViewById(R.id.postAuthorUsername);
            imageDotsContainer = itemView.findViewById(R.id.imageDotsContainer);
            imagesBlock = itemView.findViewById(R.id.imagesBlock);
            imagesPager = itemView.findViewById(R.id.postImagesPager);
            imageCounter = itemView.findViewById(R.id.imageCounter);
            likesCountText = itemView.findViewById(R.id.likesCountText);
            commentsCountText = itemView.findViewById(R.id.commentsCountText);
            repostsCountText = itemView.findViewById(R.id.repostsCountText);
            savesCountText = itemView.findViewById(R.id.savesCountText);
        }

        public void bind(Post post,
                         FirebaseFirestore db,
                         ProfilePostsAdapter.ImageLoader imageLoader,
                         SimpleDateFormat sdf) {

            // --- Автор ---
            postAuthorUsername.setText("@user");
            postAuthorAvatar.setImageResource(R.drawable.default_profile);

            if (post.authorId != null) {
                db.collection("User")
                        .document(post.authorId)
                        .get()
                        .addOnSuccessListener(userSnap -> {
                            if (userSnap != null && userSnap.exists()) {
                                String username = userSnap.getString("username");
                                String imageBase64 = userSnap.getString("image");

                                if (username != null && !username.isEmpty()) {
                                    postAuthorUsername.setText("@" + username);
                                }

                                if (imageBase64 != null && !imageBase64.isEmpty()) {
                                    Bitmap bmp = imageLoader.base64ToBitmap(imageBase64);
                                    if (bmp != null) {
                                        postAuthorAvatar.setImageBitmap(bmp);
                                    }
                                }
                            }
                        });
            }

            // --- Текст ---
            if (post.text != null && !post.text.trim().isEmpty()) {
                postText.setText(post.text);
                postText.setVisibility(View.VISIBLE);
            } else {
                postText.setVisibility(View.GONE);
            }

            // --- Дата ---
            if (post.createdAt != null) {
                String formatted = sdf.format(post.createdAt.toDate());
                postDate.setText(formatted);
            } else {
                postDate.setText("");
            }

            // --- Слайдер + индикаторы: базовая инициализация ---
            imageDotsContainer.removeAllViews();
            imageDotsContainer.setVisibility(View.GONE);
            imageCounter.setVisibility(View.GONE);
            pagesCount = 0;

            imagesPager.setAdapter(null);
            imagesPager.setVisibility(View.GONE);
            imagesBlock.setVisibility(View.GONE);

            db.collection("Image")
                    .whereEqualTo("postId", post.postId)
                    .get()
                    .addOnSuccessListener(imageSnap -> {

                        List<Bitmap> bitmaps = new ArrayList<>();
                        if (!imageSnap.isEmpty()) {
                            for (var imgDoc : imageSnap.getDocuments()) {
                                Image image = imgDoc.toObject(Image.class);
                                if (image != null && image.base64 != null && !image.base64.isEmpty()) {
                                    Bitmap bmp = imageLoader.base64ToBitmap(image.base64);
                                    if (bmp != null) {
                                        bitmaps.add(bmp);
                                    }
                                }
                            }
                        }

                        if (!bitmaps.isEmpty()) {
                            pagesCount = bitmaps.size();

                            imagesBlock.setVisibility(View.VISIBLE);
                            imagesPager.setVisibility(View.VISIBLE);
                            imagesPager.setAdapter(new PostImagesPagerAdapter(bitmaps));

                            if (pagesCount > 1) {
                                imageCounter.setVisibility(View.VISIBLE);
                                imageCounter.setText("1/" + pagesCount);
                            } else {
                                imageCounter.setVisibility(View.GONE);
                            }

                            if (pagesCount > 1) {
                                setupDots(pagesCount);
                                imageDotsContainer.setVisibility(View.VISIBLE);

                                imagesPager.registerOnPageChangeCallback(
                                        new ViewPager2.OnPageChangeCallback() {
                                            @Override
                                            public void onPageSelected(int position) {
                                                super.onPageSelected(position);
                                                updateDots(position);
                                                imageCounter.setText((position + 1) + "/" + pagesCount);
                                            }
                                        }
                                );
                                updateDots(0);
                            } else {
                                imageDotsContainer.setVisibility(View.GONE);
                            }
                        } else {
                            pagesCount = 0;
                            imagesPager.setAdapter(null);
                            imagesPager.setVisibility(View.GONE);
                            imagesBlock.setVisibility(View.GONE);
                            imageCounter.setVisibility(View.GONE);
                            imageDotsContainer.setVisibility(View.GONE);
                        }
                    });

            // --- Лайки ---
            String currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : null;

            btnLike.setImageResource(R.drawable.ic_heart);
            likesCountText.setVisibility(View.GONE);
            likesCountText.setText("0");

            db.collection("Like")
                    .whereEqualTo("postId", post.postId)
                    .get()
                    .addOnSuccessListener(snap -> {
                        final int[] count = { snap.size() };

                        if (count[0] > 0) {
                            likesCountText.setVisibility(View.VISIBLE);
                            likesCountText.setText(String.valueOf(count[0]));
                        } else {
                            likesCountText.setVisibility(View.GONE);
                        }

                        boolean[] isLiked = {false};
                        String[] likeDocId = {null};

                        for (var doc : snap.getDocuments()) {
                            String userId = doc.getString("userId");
                            if (currentUserId != null && currentUserId.equals(userId)) {
                                isLiked[0] = true;
                                likeDocId[0] = doc.getId();
                                break;
                            }
                        }

                        updateLikeIcon(isLiked[0]);

                        btnLike.setOnClickListener(v -> {
                            if (currentUserId == null) return;

                            if (!isLiked[0]) {
                                String newId = db.collection("Like").document().getId();
                                Like like = new Like(newId, currentUserId);
                                like.postId = post.postId;
                                like.createdAt = Timestamp.now();

                                db.collection("Like").document(newId)
                                        .set(like)
                                        .addOnSuccessListener(a -> {
                                            isLiked[0] = true;
                                            likeDocId[0] = newId;

                                            count[0] = count[0] + 1;
                                            likesCountText.setVisibility(View.VISIBLE);
                                            likesCountText.setText(String.valueOf(count[0]));
                                            updateLikeIcon(true);
                                        });
                            } else {
                                if (likeDocId[0] == null) return;

                                db.collection("Like").document(likeDocId[0])
                                        .delete()
                                        .addOnSuccessListener(a -> {
                                            isLiked[0] = false;
                                            likeDocId[0] = null;

                                            count[0] = Math.max(0, count[0] - 1);
                                            if (count[0] > 0) {
                                                likesCountText.setVisibility(View.VISIBLE);
                                                likesCountText.setText(String.valueOf(count[0]));
                                            } else {
                                                likesCountText.setVisibility(View.GONE);
                                            }
                                            updateLikeIcon(false);
                                        });
                            }
                        });

                        likesCountText.setOnClickListener(v -> {
                            if (count[0] <= 0) return;
                            showLikesDialog(db, post.postId);
                        });
                    });

            // --- Меню ---
            btnMenu.setOnClickListener(v -> {
                Context ctx = v.getContext();
                android.widget.PopupMenu popup = new android.widget.PopupMenu(ctx, v);
                popup.getMenu().add("Редактировать");
                popup.getMenu().add("Удалить пост");

                popup.setOnMenuItemClickListener(item -> {
                    String title = item.getTitle().toString();
                    if (title.equals("Редактировать")) {
                        // TODO: вызвать диалог/экран редактирования
                    } else if (title.equals("Удалить пост")) {
                        db.collection("Post").document(post.postId)
                                .delete();
                    }
                    return true;
                });

                popup.show();
            });
        }

        private void showLikesDialog(FirebaseFirestore db, String postId) {
            Context ctx = itemView.getContext();  // уже есть

            Dialog dialog = new Dialog(ctx);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

            RecyclerView rv = new RecyclerView(ctx);
            rv.setLayoutManager(new LinearLayoutManager(ctx));
            dialog.setContentView(rv);

            if (dialog.getWindow() != null) {
                dialog.getWindow().setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }

            List<String> userIds = new ArrayList<>();

            LikesUsersAdapter adapter = new LikesUsersAdapter(userIds, userId -> {
                android.content.Intent intent =
                        new android.content.Intent(ctx, Profile.class);
                intent.putExtra("USER_ID", userId);
                ctx.startActivity(intent);

                if (ctx instanceof android.app.Activity) {
                    ((android.app.Activity) ctx).overridePendingTransition(0, 0);
                }

                dialog.dismiss();
            });

            rv.setAdapter(adapter);

            db.collection("Like")
                    .whereEqualTo("postId", postId)
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (snap.isEmpty()) return;

                        userIds.clear();
                        for (var doc : snap.getDocuments()) {
                            String uid = doc.getString("userId");
                            if (uid != null) userIds.add(uid);
                        }
                        adapter.notifyDataSetChanged();
                    });

            dialog.show();
        }

        private void updateLikeIcon(boolean isLiked) {
            if (isLiked) {
                btnLike.setImageResource(R.drawable.ic_heart_filled);
            } else {
                btnLike.setImageResource(R.drawable.ic_heart);
            }
        }




        // --- точки для карусели ---
        private void setupDots(int count) {
            imageDotsContainer.removeAllViews();

            int dotsToShow = Math.min(count, MAX_DOTS);
            for (int i = 0; i < dotsToShow; i++) {
                View dot = new View(imageDotsContainer.getContext());
                int size = (int) (6 * imageDotsContainer.getResources()
                        .getDisplayMetrics().density);
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(size, size);
                lp.setMargins(size / 2, 0, size / 2, 0);
                dot.setLayoutParams(lp);
                dot.setBackgroundResource(R.drawable.dot_inactive);
                imageDotsContainer.addView(dot);
            }
        }

        private void updateDots(int selected) {
            if (pagesCount <= 1) return;

            int dotsCount = imageDotsContainer.getChildCount();
            if (dotsCount == 0) return;

            if (pagesCount <= MAX_DOTS) {
                for (int i = 0; i < dotsCount; i++) {
                    View dot = imageDotsContainer.getChildAt(i);
                    if (i == selected) {
                        dot.setBackgroundResource(R.drawable.dot_active);
                        dot.setScaleX(1.2f);
                        dot.setScaleY(1.2f);
                    } else {
                        dot.setBackgroundResource(R.drawable.dot_inactive);
                        dot.setScaleX(1f);
                        dot.setScaleY(1f);
                    }
                }
                return;
            }

            int windowSize = dotsCount;
            int half = windowSize / 2;

            int start;
            if (selected <= half) {
                start = 0;
            } else if (selected >= pagesCount - half - 1) {
                start = pagesCount - windowSize;
            } else {
                start = selected - half;
            }

            for (int i = 0; i < windowSize; i++) {
                View dot = imageDotsContainer.getChildAt(i);
                int pageIndex = start + i;

                if (pageIndex == selected) {
                    dot.setBackgroundResource(R.drawable.dot_active);
                    dot.setScaleX(1.2f);
                    dot.setScaleY(1.2f);
                } else {
                    dot.setBackgroundResource(R.drawable.dot_inactive);
                    dot.setScaleX(1f);
                    dot.setScaleY(1f);
                }
            }
        }
    }
}