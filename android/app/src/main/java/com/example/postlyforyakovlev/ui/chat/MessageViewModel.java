package com.example.postlyforyakovlev.ui.chat;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.postlyforyakovlev.data.dto.messages.MessageItem;
import com.example.postlyforyakovlev.data.network.ApiCallback;
import com.example.postlyforyakovlev.data.repository.MessageRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class MessageViewModel extends AndroidViewModel {
    private final MessageRepository repository;
    private final MutableLiveData<List<MessageItem>> messages = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    private String chatId;
    private boolean loadingMore = false;
    private boolean allLoaded = false;

    private long openedAt = 0;

    public MessageViewModel(@NonNull Application application) {
        super(application);
        repository = new MessageRepository(application);
    }

    public LiveData<List<MessageItem>> getMessages() { return messages; }
    public LiveData<String> getError() { return error; }
    public LiveData<Boolean> getLoading() { return loading; }

    public void load(String chatId) {
        if (chatId == null || chatId.equals(this.chatId)) return;
        this.chatId = chatId;
        allLoaded = false;
        loading.setValue(true);
        openedAt = System.currentTimeMillis();
        repository.getMessages(chatId, new ApiCallback<List<MessageItem>>() {
            @Override
            public void onSuccess(List<MessageItem> result) {
                messages.postValue(result);
                loading.postValue(false);
            }

            @Override
            public void onError(String errorMessage) {
                error.postValue(errorMessage);
                loading.postValue(false);
                ViewModelReset();
            }
        });
    }

    private void ViewModelReset() {
        chatId = null;
    }

    public void loadMore() {
        List<MessageItem> current = messages.getValue();
        if (chatId == null || loadingMore || allLoaded
                || current == null || current.isEmpty()) return;

        loadingMore = true;
        MessageItem oldest = current.get(current.size() - 1);
        repository.getMoreMessages(chatId, oldest.getId(), oldest.getCreatedAt(),
                new ApiCallback<List<MessageItem>>() {
                    @Override
                    public void onSuccess(List<MessageItem> older) {
                        if (older.isEmpty()) {
                            allLoaded = true;
                        } else {
                            List<MessageItem> merged = new ArrayList<>(current);
                            merged.addAll(older);
                            messages.postValue(merged);
                        }
                        loadingMore = false;
                    }

                    @Override
                    public void onError(String errorMessage) {
                        error.postValue(errorMessage);
                        loadingMore = false;
                    }
                });
    }

    public void onNewMessage(MessageItem m){
        Log.d("WS", "onNewMessage: chat=" + m.getChatId() + " мой=" + chatId
                + " список=" + (messages.getValue() == null ? "null" : messages.getValue().size()));
        if (!Objects.equals(chatId, m.getChatId())) return;

        List<MessageItem> current = messages.getValue();
        if (current==null) return;

        for (MessageItem existing : current){
            if (Objects.equals(existing.getId(), m.getId())) return;
        }

        List<MessageItem> updated = new ArrayList<>(current.size() + 1);
        updated.add(m);
        updated.addAll(current);
        messages.setValue(updated);
        Log.d("WS", "добавлено, теперь " + updated.size());
    }

    public void onReconnected(long stamp){
        if (chatId == null || stamp< openedAt) return;

        repository.getMessages(chatId, new ApiCallback<List<MessageItem>>() {
            @Override
            public void onSuccess(List<MessageItem> fresh) {
                messages.postValue(merge(messages.getValue(), fresh));
            }

            @Override
            public void onError(String errorMessage) {

            }
        });
    }

    private List<MessageItem> merge(List<MessageItem> current, List<MessageItem> fresh) {
        if (current == null || current.isEmpty() || fresh.isEmpty()) return fresh;

        String oldestFreshId = fresh.get(fresh.size() - 1).getId();
        int idx = -1;
        for (int i = 0; i < current.size(); i++) {
            if (Objects.equals(current.get(i).getId(), oldestFreshId)) { idx = i; break; }
        }
        if (idx < 0) return fresh;

        List<MessageItem> merged = new ArrayList<>(fresh);
        merged.addAll(current.subList(idx + 1, current.size()));
        return merged;
    }
}