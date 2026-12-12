package com.example.postlyforyakovlev.ui.friends;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.postlyforyakovlev.R;


public class FriendsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_friends, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView recyclerView = view.findViewById(R.id.friendRecycler);
        FriendsAdapter adapter = new FriendsAdapter(new FriendsAdapter.Listener() {
            @Override public void onAccept(String id)  { toast("принять " + id); }
            @Override public void onDecline(String id) { toast("отклонить " + id); }
            @Override public void onCancel(String id)  { toast("отменить " + id); }
            @Override public void onFriendClick(FriendsRow row) { toast(row.title); }
        });
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        FriendsViewModel vm = new ViewModelProvider(this).get(FriendsViewModel.class);
        vm.getRows().observe(getViewLifecycleOwner(), adapter::submitList);
        vm.getError().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
        });
    }

    private void toast(String mes){
        Toast.makeText(requireContext(), mes, Toast.LENGTH_SHORT).show();
    }
}