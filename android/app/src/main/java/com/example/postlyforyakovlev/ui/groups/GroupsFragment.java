package com.example.postlyforyakovlev.ui.groups;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.postlyforyakovlev.R;
import com.example.postlyforyakovlev.ui.chat.ChatFragment;
import com.example.postlyforyakovlev.ui.chatlist.ChatAdapter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class GroupsFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_groups, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView recycler = view.findViewById(R.id.groupsRecycler);
        TextView empty = view.findViewById(R.id.groupsEmpty);

        ChatAdapter adapter = new ChatAdapter(chat -> {
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, ChatFragment.newInstance(chat.getId(), chat.getName(), true))
                    .addToBackStack(null)
                    .commit();
        });

        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        GroupsViewModel vm = new ViewModelProvider(this).get(GroupsViewModel.class);

        view.findViewById(R.id.fabAddGroup).setOnClickListener(v -> showNameDialog(vm));

        vm.getGroups().observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            empty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });

        vm.getInfo().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        });

        vm.getError().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        });
    }
    private void showNameDialog(GroupsViewModel vm){
        EditText input = new EditText(requireContext());
        input.setHint("Название группы");
        input.setSingleLine(true);

        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout holder = new FrameLayout(requireContext());
        holder.setPadding(pad, pad / 2, pad, 0);
        holder.addView(input);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Новая группа")
                .setView(holder)
                .setPositiveButton("Далее", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()){
                        Toast.makeText(requireContext(), "Введите название", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    showNameDialog(vm, name);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showNameDialog(GroupsViewModel vm, String name){
        List<String> friends = vm.getFriendNames();
        if (friends.isEmpty()){
            Toast.makeText(requireContext(), "Список друзей пуст или еще не загрузился", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = friends.toArray(new String[0]);
        boolean[] checked = new boolean[items.length];

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Участники")
                .setMultiChoiceItems(items, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Создать", (d,w)->{
                    List<String> members = new ArrayList<>();
                    for (int i = 0; i < items.length; i++){
                        if (checked[i]) members.add(items[i]);
                    }
                    if (members.isEmpty()){
                        Toast.makeText(requireContext(), "Выберите хотя бы одного участника", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    vm.createGroup(name, members);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}







