package com.example.postlyforyakovlev.ui.friends;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.postlyforyakovlev.R;
import com.example.postlyforyakovlev.ui.friends.FriendsRow;

import java.util.Objects;

public class FriendsAdapter extends ListAdapter<FriendsRow, RecyclerView.ViewHolder> {

    public interface Listener {
        void onAccept(String requestId);
        void onDecline(String requestId);
        void onCancel(String requestId);
        void onFriendClick(FriendsRow row);
        void onFriendLongClick(FriendsRow row);
    }

    private final Listener listener;

    private static final DiffUtil.ItemCallback<FriendsRow> DIFF = new DiffUtil.ItemCallback<FriendsRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull FriendsRow a, @NonNull FriendsRow b) {
            return a.type == b.type && Objects.equals(a.id, b.id);
        }
        @Override
        public boolean areContentsTheSame(@NonNull FriendsRow a, @NonNull FriendsRow b) {
            return Objects.equals(a.title, b.title);
        }
    };

    public FriendsAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case FriendsRow.HEADER:
                return new HeaderVH(inf.inflate(R.layout.item_header, parent, false));
            case FriendsRow.REQUEST_IN:
            case FriendsRow.REQUEST_OUT:
                return new RequestVH(inf.inflate(R.layout.item_request, parent, false));
            default:
                return new FriendVH(inf.inflate(R.layout.item_friend, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        FriendsRow row = getItem(position);
        switch (row.type) {
            case FriendsRow.HEADER:
                ((HeaderVH) holder).title.setText(row.title);
                break;
            case FriendsRow.REQUEST_IN:
                ((RequestVH) holder).bindIncoming(row, listener);
                break;
            case FriendsRow.REQUEST_OUT:
                ((RequestVH) holder).bindOutgoing(row, listener);
                break;
            default:
                ((FriendVH) holder).bind(row, listener);
        }
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        final TextView title;
        HeaderVH(View v) { super(v); title = v.findViewById(R.id.headerTitle); }
    }

    static class FriendVH extends RecyclerView.ViewHolder {
        final TextView name;
        FriendVH(View v) { super(v); name = v.findViewById(R.id.friendName); }
        void bind(FriendsRow row, Listener l) {
            name.setText(row.title);
            itemView.setOnClickListener(x -> l.onFriendClick(row));
            itemView.setOnLongClickListener(x -> {
                l.onFriendLongClick(row);
                return true;
            });
        }
    }

    static class RequestVH extends RecyclerView.ViewHolder {
        final TextView name;
        final Button primary, secondary;
        RequestVH(View v) {
            super(v);
            name = v.findViewById(R.id.requestName);
            primary = v.findViewById(R.id.btnPrimary);
            secondary = v.findViewById(R.id.btnSecondary);
        }
        void bindIncoming(FriendsRow row, Listener l) {
            name.setText(row.title);
            primary.setText("Принять");
            secondary.setVisibility(View.VISIBLE);
            secondary.setText("Отклонить");
            primary.setOnClickListener(x -> l.onAccept(row.id));
            secondary.setOnClickListener(x -> l.onDecline(row.id));
        }
        void bindOutgoing(FriendsRow row, Listener l) {
            name.setText(row.title);
            primary.setText("Отменить");
            secondary.setVisibility(View.GONE);
            primary.setOnClickListener(x -> l.onCancel(row.id));
        }
    }
}