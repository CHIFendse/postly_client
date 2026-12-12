package com.example.postlyforyakovlev.ui.friends;

public class FriendsRow {
    public static final int HEADER = 0;
    public static final int REQUEST_IN = 1;
    public static final int REQUEST_OUT = 2;
    public static final int FRIEND = 3;

    public final int type;
    public final String id;
    public final String title;

    public FriendsRow(int type, String id, String title){
        this.type = type;
        this.id = id;
        this.title = title;
    }
}
