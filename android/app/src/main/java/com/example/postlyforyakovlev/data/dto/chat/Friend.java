package com.example.postlyforyakovlev.data.dto.chat;

import com.google.gson.annotations.SerializedName;

public class Friend {
    @SerializedName("avatar_url")
    private String avatarUrl;
    private String id;
    private String username;

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }
}
