package com.example.postlyforyakovlev.ui.friends;

import android.app.Application;
import android.content.Context;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.postlyforyakovlev.data.dto.chat.ChatItem;
import com.example.postlyforyakovlev.data.dto.chat.Friend;
import com.example.postlyforyakovlev.data.dto.chat.FriendRequest;
import com.example.postlyforyakovlev.data.dto.init.InitClientResponse;
import com.example.postlyforyakovlev.data.events.ChatTarget;
import com.example.postlyforyakovlev.data.events.Event;
import com.example.postlyforyakovlev.data.local.SessionManager;
import com.example.postlyforyakovlev.data.network.ApiCallback;
import com.example.postlyforyakovlev.data.network.ApiClient;
import com.example.postlyforyakovlev.data.repository.FriendRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class FriendsViewModel extends AndroidViewModel {
    private final FriendRepository friendRepository;
    private InitClientResponse last;
    private boolean creatingChat = false;
    private final MutableLiveData<List<FriendsRow>> rows = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> info = new MutableLiveData<>();
    private MutableLiveData<Event<ChatTarget>> openChatEvent = new MutableLiveData<>();

    public FriendsViewModel(Application app){
        super(app);
        friendRepository = new FriendRepository(app);
        loadFriends();
    }

    public void loadFriends(){
        friendRepository.load(new ApiCallback<InitClientResponse>() {
            @Override
            public void onSuccess(InitClientResponse result) {
                last = result;
                rows.postValue(buildRows(result));
            }

            @Override
            public void onError(String errorMessage) {
                error.postValue(errorMessage);
            }
        });
    }

    public void openChat(FriendsRow friend){
        String chatId = findChatId(friend.id);

        if (chatId != null){
            openChatEvent.setValue(new Event<>(new ChatTarget(chatId, friend.title)));
            return;
        }
        if (creatingChat) return;
        creatingChat = true;

        String me = new SessionManager(getApplication()).getUsername();

        friendRepository.createChat(me, friend.title, new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                reloadAndOpen(friend, "Чат создан, но не найден");
            }

            @Override
            public void onError(String errorMessage) {
                reloadAndOpen(friend, errorMessage);
            }
        });
    }

    private void reloadAndOpen(FriendsRow friend, String errorIfMissing){
        friendRepository.load(new ApiCallback<InitClientResponse>() {
            @Override
            public void onSuccess(InitClientResponse r) {
                last = r;
                rows.postValue(buildRows(r));
                creatingChat = false;
                String id = findChatId(friend.id);
                if (id != null){
                    openChatEvent.postValue(new Event<>(new ChatTarget(id, friend.title)));
                } else {
                    error.postValue(errorIfMissing);
                }
            }

            @Override
            public void onError(String errorMessage) {
                creatingChat = false;
                error.postValue(errorMessage);
            }
        });
    }

    private List<FriendsRow> buildRows(InitClientResponse r) {
        List<FriendsRow> rows = new ArrayList<>();

        List<FriendRequest> incoming = r.getFriendRequests();
        if (!incoming.isEmpty()) {
            rows.add(new FriendsRow(FriendsRow.HEADER, "h_in", "Заявки в друзья (" + incoming.size() + ")"));
            for (FriendRequest q : incoming) {
                rows.add(new FriendsRow(FriendsRow.REQUEST_IN, q.getId(), q.getUsername()));
            }
        }

        List<FriendRequest> outgoing = r.getSentRequests();
        if (!outgoing.isEmpty()) {
            rows.add(new FriendsRow(FriendsRow.HEADER, "h_out", "Отправленные заявки (" + outgoing.size() + ")"));
            for (FriendRequest q : outgoing) {
                rows.add(new FriendsRow(FriendsRow.REQUEST_OUT, q.getId(), q.getUsername()));
            }
        }

        List<Friend> friends = r.getFriends();
        if (!friends.isEmpty()) {
            rows.add(new FriendsRow(FriendsRow.HEADER, "h_friends", "Друзья (" + friends.size() + ")"));
            for (Friend f : friends) {
                rows.add(new FriendsRow(FriendsRow.FRIEND, f.getId(), f.getUsername()));
            }
        }
        return rows;
    }

    private ApiCallback<Void> afterAction(String successMessage){
        return new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (successMessage != null) info.postValue(successMessage);
                loadFriends();
            }

            @Override
            public void onError(String errorMessage) {
                error.postValue(errorMessage);
            }
        };
    }

    private String findChatId(String friendId){
        if (last == null) return null;
        for (ChatItem c : last.getChats()){
            if (Objects.equals(c.getUserId(), friendId)) return c.getId();
        }
        return null;
    }

    public void sendRequest(String username){
        friendRepository.sendRequest(username,afterAction("Заявка отправлена"));
    }

    public void accept(String requestId){
        friendRepository.acceptRequest(requestId, afterAction(null));
    }

    public void decline(String requestId){
        friendRepository.declineRequest(requestId, afterAction(null));
    }

    public void cancel(String requestId){
        friendRepository.cancelRequest(requestId, afterAction(null));
    }

    public void delete(String friendName){
        friendRepository.deleteFriend(friendName, afterAction("Друг удален"));
    }

    public LiveData<List<FriendsRow>> getRows(){
        return rows;
    }

    public LiveData<String> getError(){
        return error;
    }

    public LiveData<String> getInfo(){
        return info;
    }

    public LiveData<Event<ChatTarget>> getOpenChat(){
        return openChatEvent;
    }
}
