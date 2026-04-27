package com.yasiru.flashlight;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

public class FragmentSetting extends Fragment {
    private SwitchCompat switchAutoLaunch;
    private SwitchCompat switchSoundEffects;
    private SwitchCompat switchLowBatteryAutoOff;
    private SwitchCompat switchKeepOnLock;
    private SharedPreferences preferences;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_setting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        preferences = AppPreferences.get(requireContext());
        switchAutoLaunch = view.findViewById(R.id.switchAutoLaunch);
        switchSoundEffects = view.findViewById(R.id.switchSoundEffects);
        switchLowBatteryAutoOff = view.findViewById(R.id.switchLowBatteryAutoOff);
        switchKeepOnLock = view.findViewById(R.id.switchKeepOnLock);

        boolean autoOnAtLaunch = preferences.getBoolean(AppPreferences.KEY_AUTO_ON_AT_LAUNCH, false);
        boolean soundEffects = preferences.getBoolean(AppPreferences.KEY_SOUND_EFFECTS, true);
        boolean lowBatteryAutoOff = preferences.getBoolean(AppPreferences.KEY_LOW_BATTERY_AUTO_OFF, true);
        boolean keepOnLock = preferences.getBoolean(AppPreferences.KEY_KEEP_FLASHLIGHT_ON_LOCK, false);

        switchAutoLaunch.setChecked(autoOnAtLaunch);
        switchSoundEffects.setChecked(soundEffects);
        switchLowBatteryAutoOff.setChecked(lowBatteryAutoOff);
        switchKeepOnLock.setChecked(keepOnLock);

        switchAutoLaunch.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferences.edit().putBoolean(AppPreferences.KEY_AUTO_ON_AT_LAUNCH, isChecked).apply());

        switchSoundEffects.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferences.edit().putBoolean(AppPreferences.KEY_SOUND_EFFECTS, isChecked).apply());

        switchLowBatteryAutoOff.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferences.edit().putBoolean(AppPreferences.KEY_LOW_BATTERY_AUTO_OFF, isChecked).apply());

        switchKeepOnLock.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferences.edit().putBoolean(AppPreferences.KEY_KEEP_FLASHLIGHT_ON_LOCK, isChecked).apply());
    }
}
