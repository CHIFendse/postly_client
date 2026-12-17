package com.example.postlyforyakovlev.ui.groups;

import android.app.Application;
import android.content.Context;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.postlyforyakovlev.data.dto.chat.ChatItem;
import com.example.postlyforyakovlev.data.dto.chat.Friend;
import com.example.postlyforyakovlev.data.dto.init.InitClientResponse;
import com.example.postlyforyakovlev.data.network.ApiCallback;
import com.example.postlyforyakovlev.data.repository.ChatListRepository;
import com.example.postlyforyakovlev.data.repository.FriendRepository;

import java.util.ArrayList;
import java.util.List;

public class GroupsViewModel extends AndroidViewModel {
    private InitClientResponse last;
    private final MutableLiveData<String> info = new MutableLiveData<>();
    private final FriendRepository repository;
    private final MutableLiveData<List<ChatItem>> groups = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public GroupsViewModel(Application app) {
        super(app);
        this.repository = new FriendRepository(app);
        loadGroups();
    }

    private void loadGroups(){
        repository.load(new ApiCallback<InitClientResponse>() {
            @Override
            public void onSuccess(InitClientResponse result) {
                last = result;
                List<ChatItem> list = new ArrayList<>(result.getGroups());
                list.sort((a,b) -> Long.compare(b.getUpdatedAt(), a.getUpdatedAt()));
                groups.postValue(list);
            }

            @Override
            public void onError(String errorMessage) {
                error.postValue(errorMessage);
            }
        });
    }

    public List<String> getFriendNames() {
        List<String> names = new ArrayList<>();
        if (last!=null){
            for (Friend f : last.getFriends()) names.add(f.getUsername());
        }
        return names;
    }

    public void createGroup(String name, List<String> members){
        repository.createGroup(name, members, new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                info.postValue("Группа создана");
                loadGroups();
            }

            @Override
            public void onError(String errorMessage) {
                error.postValue(errorMessage);
            }
        });
    }

    public LiveData<List<ChatItem>> getGroups(){
        return groups;
    }
    public LiveData<String> getError(){
        return error;
    }
    public LiveData<String> getInfo(){ return info; }
}
