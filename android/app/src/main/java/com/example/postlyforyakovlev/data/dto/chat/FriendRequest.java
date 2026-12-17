package com.example.postlyforyakovlev.data.dto.chat;

import com.google.gson.annotations.SerializedName;

public class FriendRequest {
    @SerializedName("avatar_url")
    private String avatarUrl;

    @SerializedName("created_at")
    private Long createdAt;

    private String id;

    @SerializedName("receiver_id")
    private String receiverId;

    @SerializedName("sender_id")
    private String senderId;

    private String username;


    public String getAvatarUrl() {
        return avatarUrl;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public String getId() {
        return id;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public String getSenderId() {
        return senderId;
    }

    public String getUsername() {
        return username;
    }
}
