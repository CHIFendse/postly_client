package com.example.postlyforyakovlev;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.example.postlyforyakovlev.data.network.AuthEvents;
import com.example.postlyforyakovlev.data.network.ChatSocket;
import com.example.postlyforyakovlev.data.repository.AuthRepository;
import com.example.postlyforyakovlev.ui.auth.LoginFragment;
import com.example.postlyforyakovlev.ui.auth.RegistrationFragment;
import com.example.postlyforyakovlev.ui.chatlist.ChatListFragment;
import com.example.postlyforyakovlev.ui.friends.FriendsFragment;
import com.example.postlyforyakovlev.ui.groups.GroupsFragment;
import com.example.postlyforyakovlev.ui.settings.SettingsFragment;
import com.example.postlyforyakovlev.ui.start.StartupViewModel;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {
    private BottomNavigationView bottomNav;
    private final long createdAt = System.currentTimeMillis();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        bottomNav = findViewById(R.id.bottom_nav);
        setupBottomNav();

        StartupViewModel vm = new ViewModelProvider(this).get(StartupViewModel.class);
        vm.getDestination().observe(this, dest -> {
            if (dest == StartupViewModel.Destination.LOADING) return;

            if (getSupportFragmentManager().findFragmentById(R.id.fragment_container) != null) return;

            openRootFragment(dest == StartupViewModel.Destination.CHAT_LIST
                    ? new ChatListFragment()
                    : new LoginFragment());
        });

        AuthEvents.loggedOut().observe(this, stamp -> {
            if (stamp<createdAt) return;

            ChatSocket.get().disconnect();
            getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            openRootFragment(new LoginFragment());
        });
    }

    private void setupBottomNav() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment target;
            if (id == R.id.nav_chats) {
                target = new ChatListFragment();
            } else if (id == R.id.nav_groups) {
                target = new GroupsFragment();
            } else if (id == R.id.nav_friends) {
                target = new FriendsFragment();
            } else if (id == R.id.nav_settings) {
                target = new SettingsFragment();
            } else {
                return false;
            }
            openRootFragment(target);
            return true;
        });

        bottomNav.setOnItemReselectedListener(item -> { });

        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                        int itemId = tabIdFor(f);
                        if (itemId == 0) {
                            bottomNav.setVisibility(View.GONE);
                        } else {
                            bottomNav.setVisibility(View.VISIBLE);
                            bottomNav.getMenu().findItem(itemId).setChecked(true);
                        }

                        if (itemId != 0){
                            ChatSocket.get().connect(MainActivity.this);
                        } else if (f instanceof LoginFragment || f instanceof RegistrationFragment){
                            ChatSocket.get().disconnect();
                        }
                    }
                }, false);
    }


    private int tabIdFor(Fragment f) {
        if (f instanceof ChatListFragment) return R.id.nav_chats;
        if (f instanceof GroupsFragment) return R.id.nav_groups;
        if (f instanceof FriendsFragment) return R.id.nav_friends;
        if (f instanceof SettingsFragment) return R.id.nav_settings;
        return 0;
    }

    private void openRootFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }
}