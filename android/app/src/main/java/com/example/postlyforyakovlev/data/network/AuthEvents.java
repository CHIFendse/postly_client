package com.example.postlyforyakovlev.data.network;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

public final class AuthEvents {
    private static final MutableLiveData<Long> loggedOut = new MutableLiveData<>();
    private AuthEvents(){}
    public static LiveData<Long> loggedOut() { return loggedOut; }
    public static void notifyLoggerOut(){
        loggedOut.postValue(System.currentTimeMillis());
    }
}
