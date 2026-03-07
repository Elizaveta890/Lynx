package com.example.lynx;

import android.content.SyncRequest;

import com.google.firebase.Timestamp;

public class ModerationAction {
    public String actionId, moderatorId, targetUserId, postId, cpmmentId, actionType, reason;
    public Timestamp performedAt;

    public ModerationAction() {}
    public ModerationAction(String actionId, String moderatorId, String actionType, String reason) {
        this.actionId = actionId;
        this.moderatorId = moderatorId;
        this.actionType = actionType;
        this.reason = reason;
    }
}


