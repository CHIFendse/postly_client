package com.example.postlyforyakovlev.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.postlyforyakovlev.R;
import com.example.postlyforyakovlev.data.local.SessionManager;
import com.example.postlyforyakovlev.data.network.AuthEvents;

public class SettingsFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SessionManager session = new SessionManager(requireContext());
        ((TextView) view.findViewById(R.id.settingsUsername)).setText(session.getUsername());

        view.findViewById(R.id.logoutButton).setOnClickListener(v -> {
            session.clearSession();
            AuthEvents.notifyLoggerOut();
        });
    }
}