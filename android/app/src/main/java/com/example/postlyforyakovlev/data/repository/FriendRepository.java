package com.example.postlyforyakovlev.data.repository;

import static com.example.postlyforyakovlev.config.ApiConfig.extractErrorMessage;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.example.postlyforyakovlev.config.ApiConfig;
import com.example.postlyforyakovlev.data.dto.init.InitClientResponse;
import com.example.postlyforyakovlev.data.network.ApiCallback;
import com.example.postlyforyakovlev.data.network.ApiClient;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class FriendRepository {
    private final OkHttpClient client;
    private final Gson gson = new Gson();
    private final Handler handler = new Handler(Looper.getMainLooper());

    public FriendRepository(Context context) {
        this.client = ApiClient.get(context);
    }

    public void load(ApiCallback<InitClientResponse> callback) {
        Request request = new Request.Builder()
                .url(ApiConfig.BASE_URL + "/init_client")
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                callback.onError("Нет соединения с сервером");
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (Response res = response) {
                    String body = res.body() != null ? res.body().string() : "";
                    if (!res.isSuccessful()) {
                        callback.onError(extractErrorMessage(body, res.code(), gson));
                        return;
                    }
                    InitClientResponse parsed = gson.fromJson(body, InitClientResponse.class);
                    if (parsed == null) {
                        callback.onError("Пустой ответ сервера");
                        return;
                    }
                    callback.onSuccess(parsed);
                } catch (IOException e) {
                    callback.onError("Ошибка чтения ответа");
                } catch (JsonSyntaxException e) {
                    callback.onError("Не удалось прочитать ответ сервера");
                }
            }
        });
    }

    private void post(String path, JsonObject body, ApiCallback<Void> callback){
        RequestBody requestBody = RequestBody.create(body.toString(), ApiConfig.JSON_MEDIA_TYPE);
        Request request = new Request.Builder()
                .url(ApiConfig.BASE_URL + path)
                .post(requestBody)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                callback.onError("Нет соединения с сервером");
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                try (Response res = response) {
                    String text = res.body() != null ? res.body().string() : "";
                    if (!res.isSuccessful()){
                        callback.onError(extractErrorMessage(text, res.code(), gson));
                        return;
                    }
                    callback.onSuccess(null);
                } catch (IOException e){
                    callback.onError("Ошибка чтения ответа");
                }
            }
        });
    }

    public void sendRequest(String username, ApiCallback<Void> cb) {
        JsonObject o = new JsonObject();
        o.addProperty("target_username", username);
        post("/sendFriendRequest", o, cb);
    }

    public void acceptRequest(String requestId, ApiCallback<Void> cb) {
        JsonObject o = new JsonObject();
        o.addProperty("request_id", requestId);
        post("/acceptFriendRequest", o, cb);
    }

    public void declineRequest(String requestId, ApiCallback<Void> cb) {
        JsonObject o = new JsonObject();
        o.addProperty("request_id", requestId);
        post("/declineFriendRequest", o, cb);
    }

    public void cancelRequest(String requestId, ApiCallback<Void> cb) {
        JsonObject o = new JsonObject();
        o.addProperty("request_id", requestId);
        post("/cancelFriendRequest", o, cb);
    }

    public void deleteFriend(String friendId, ApiCallback<Void> cb) {
        JsonObject o = new JsonObject();
        o.addProperty("friend_id", friendId);
        post("/deleteFriend", o, cb);
    }

    public void createChat(String myUsername, String targetUsername, ApiCallback<Void> cb){
        JsonObject o = new JsonObject();
        o.addProperty("username", myUsername);
        o.addProperty("target_username", targetUsername);
        post("/createChat", o, cb);
    }

    public void createGroup(String name, List<String> members, ApiCallback<Void> cb){
        JsonObject o = new JsonObject();
        o.addProperty("name", name);

        JsonArray arr = new JsonArray();
        for (String m : members) arr.add(m);
        o.add("members", arr);

        o.addProperty("is_private", false);
        o.addProperty("avatar_color", "#4A90E2");
        post("/createGroup", o, cb);
    }
}
