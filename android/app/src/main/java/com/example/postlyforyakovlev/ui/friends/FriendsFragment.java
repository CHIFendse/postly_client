package com.example.postlyforyakovlev.ui.friends;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.postlyforyakovlev.R;
import com.example.postlyforyakovlev.data.events.ChatTarget;
import com.example.postlyforyakovlev.ui.chat.ChatFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;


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

        FriendsViewModel vm = new ViewModelProvider(this).get(FriendsViewModel.class);
        EditText input = view.findViewById(R.id.friendUsernameInput);
        view.findViewById(R.id.addFriendButton).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) return;
            vm.sendRequest(name);
            input.setText("");
        });

        RecyclerView recyclerView = view.findViewById(R.id.friendRecycler);
        FriendsAdapter adapter = new FriendsAdapter(new FriendsAdapter.Listener() {
            @Override public void onAccept(String id)  { vm.accept((id)); }
            @Override public void onDecline(String id) { vm.decline(id); }
            @Override public void onCancel(String id)  { vm.cancel(id); }
            @Override public void onFriendClick(FriendsRow row) {
                vm.openChat(row);
            }
            @Override
            public void onFriendLongClick(FriendsRow row) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Удалить из друзей")
                        .setMessage(row.title)
                        .setPositiveButton("Удалить", (d, w) -> vm.delete(row.id))
                        .setNegativeButton("Отмена", null)
                        .show();
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        vm.getRows().observe(getViewLifecycleOwner(), adapter::submitList);
        vm.getError().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
        });
        vm.getInfo().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        });
        vm.getOpenChat().observe(getViewLifecycleOwner(), event -> {
            ChatTarget target = event.getContentIfNotHandled();
            if (target == null) return;

            requireActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, ChatFragment.newInstance(target.chatId, target.name))
                    .addToBackStack(null)
                    .commit();
        });
    }

    private void toast(String mes){
        Toast.makeText(requireContext(), mes, Toast.LENGTH_SHORT).show();
    }
}