package com.example.postlyforyakovlev.data.dto.init;

import com.example.postlyforyakovlev.data.dto.chat.ChatItem;
import com.example.postlyforyakovlev.data.dto.chat.Friend;
import com.example.postlyforyakovlev.data.dto.chat.FriendRequest;
import com.example.postlyforyakovlev.data.dto.chat.Group;
import com.example.postlyforyakovlev.data.dto.chat.SentRequest;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class InitClientResponse {
    private List<Friend> friends;
    @SerializedName("friend_requests")
    private List<FriendRequest> friendRequests;
    private List<ChatItem> chats;
    private List<ChatItem> groups;
    @SerializedName("sent_requests")
    private List<FriendRequest> sentRequests;


    public InitClientResponse(List<ChatItem> chats, List<Friend> friends) {
        this.chats = chats;
        this.friends = friends;
    }

    public List<ChatItem> getChats(){
        return chats == null ? new ArrayList<>() : chats;
    }

    public List<Friend> getFriends() {
        return friends==null ? new ArrayList<>() : friends;
    }

    public List<FriendRequest> getFriendRequests() {
        return friendRequests==null ? new ArrayList<>() : friendRequests;
    }

    public List<FriendRequest> getSentRequests() {
        return sentRequests==null ? new ArrayList<>() : sentRequests;
    }

    public List<ChatItem> getGroups(){
        return groups==null ? new ArrayList<>() : groups;
    }
}
