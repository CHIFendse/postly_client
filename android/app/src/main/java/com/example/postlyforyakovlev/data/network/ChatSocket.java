package com.example.postlyforyakovlev.data.network;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.postlyforyakovlev.config.ApiConfig;
import com.example.postlyforyakovlev.data.dto.messages.MessageItem;
import com.example.postlyforyakovlev.data.local.SessionManager;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

public final class ChatSocket {

    private final MutableLiveData<MessageItem> newMessages = new MutableLiveData<>();
    private final Gson json = new Gson();
    private static  ChatSocket instance;
    public WebSocket webSocket;

    public static synchronized ChatSocket get(){
        if (instance==null) instance = new ChatSocket();
        return instance;
    }

    public void connect(Context context){
        Log.d("WS", "connect вызван, webSocket=" + webSocket);
        if (webSocket != null) {
            Log.d("WS", "выход: уже подключены");
            return;
        }

        String token = new SessionManager(context).getToken();
        Log.d("WS", "токен: " + (token == null ? "NULL" : "есть, длина " + token.length()));
        if (token == null) return;


        OkHttpClient client = ApiClient.get(context)
                .newBuilder()
                .pingInterval(30, TimeUnit.SECONDS)
                .build();

        Request request = new Request.Builder()
                .url(ApiConfig.WS_URL + "?token=" + token)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(@NonNull WebSocket webSocket, @NonNull Response response) {
                Log.d("WS", "вебсокет открыт");
            }

            @Override
            public void onMessage(@NonNull WebSocket webSocket, @NonNull String text) {
                Log.d("WS", "Сообщение пришло " + text);
                try {
                    JsonObject obj = JsonParser.parseString(text).getAsJsonObject();
                    String type = obj.has("type") ? obj.get("type").getAsString() : "";

                    Log.d("WS", "разобрано: type=" + type);

                    if ("NEW_MESSAGE".equals(type)){
                        long millis = parseIsoToMillis(obj.get("created_at").getAsString());
                        obj.addProperty("created_at", millis);
                        MessageItem m = json.fromJson(obj, MessageItem.class);
                        newMessages.postValue(m);
                        Log.d("WS", "postValue: " + m.getText());
                    }


                } catch (Exception e){
                    Log.e("WS", "не удалось разобрать событие", e);
                }
            }

            @Override
            public void onClosing(@NonNull WebSocket webSocket, int code, @NonNull String reason) {
                Log.d("WS", "Вебсокет закрыт " + code + " " + reason);
                ChatSocket.this.webSocket = null;
            }

            @Override
            public void onFailure(@NonNull WebSocket ws, @NonNull Throwable t, @Nullable Response response) {
                Log.d("WS", "ошибка сети: " + t + ", код " + (response == null ? "нет" : response.code()));
                ChatSocket.this.webSocket = null;
            }
        });
    }

    public void disconnect(){
        if (webSocket!=null){
            webSocket.close(1000, "bye");
            webSocket=null;
        }
    }

    public boolean sendMessage(Context context, String chatId, String text, String username){
        Log.d("COCK", "websocket: " + webSocket==null ? "null" : "not null");
        if (webSocket==null) {
            connect(context);
            return false;
        }
        Log.e("COCK", "websocket не null");

        JsonObject obj =new JsonObject();
        obj.addProperty("type", "text");
        obj.addProperty("chat_id", chatId);
        obj.addProperty("text", text);
        obj.addProperty("username", username);

        return webSocket.send(obj.toString());
    }

    private static long parseIsoToMillis(String iso){
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(iso);
            return d == null ? System.currentTimeMillis() : d.getTime();
        } catch (ParseException e){
            return System.currentTimeMillis();
        }
    }

    public LiveData<MessageItem> getNewMessage(){
        return newMessages;
    }
}
