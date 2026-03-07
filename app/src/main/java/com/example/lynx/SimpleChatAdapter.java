package com.example.lynx;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class SimpleChatAdapter extends RecyclerView.Adapter<SimpleChatAdapter.ViewHolder> {
    private List<String> chats = new ArrayList<>();
    private OnChatClickListener listener;

    public interface OnChatClickListener {
        void onChatClick(String chatTitle);
    }

    public SimpleChatAdapter(OnChatClickListener listener) {
        this.listener = listener;
    }

    public void updateChats(List<String> newChats) {
        chats.clear();
        if (newChats != null) chats.addAll(newChats);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(android.R.layout.simple_list_item_1, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (position < chats.size()) {
            String chat = chats.get(position);
            holder.textView.setText(chat);
            holder.textView.setTextSize(16);
            holder.textView.setPadding(24, 16, 16, 16);

            holder.itemView.setOnClickListener(v -> {
                if (listener != null && position < chats.size()) {
                    listener.onChatClick(chats.get(position));
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return chats.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView textView;
        ViewHolder(@NonNull View itemView) {
            super(itemView);
            textView = itemView.findViewById(android.R.id.text1);
        }
    }
}
