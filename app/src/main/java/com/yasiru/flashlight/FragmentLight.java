package com.yasiru.flashlight;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

public class FragmentLight extends Fragment {
    private static final int REQUEST_CAMERA_PERMISSION = 1001;

    private CardView powerCircle;
    private CardView cardTimer;
    private CardView cardSOS;
    private LinearLayout powerContent;
    private View powerGlow;
    private View timerOverlay;
    private ImageView imgPower;
    private TextView txtPower;
    private TextView txtStatus;
    private SeekBar brightnessSlider;
    private EditText etMinutes;
    private EditText etSeconds;
    private TextView btnTimerCancel;
    private TextView btnTimerStart;
    private TextView txtTimerCountdown;
    private TextView txtTimerLabel;

    private CameraManager cameraManager;
    private String torchCameraId;
    private boolean isTorchOn = false;
    private int maxTorchStrength = 1;
    private int desiredTorchStrength = 1;
    private boolean brightnessControlSupported = false;
    private boolean showedBrightnessUnsupportedToast = false;
    private boolean sosModeOn = false;
    private boolean sosFlashState = false;
    private boolean pendingSosStart = false;
    private boolean pendingAutoLaunch = false;
    private long pendingTimerDurationMs = 0L;
    private boolean timerActive = false;
    private long timerEndAtMs = 0L;
    private SharedPreferences preferences;
    private boolean batteryReceiverRegistered = false;
    private boolean lowBatteryAutoOffTriggered = false;
    private boolean torchCallbackRegistered = false;

    private final Handler sosHandler = new Handler(Looper.getMainLooper());
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(@NonNull String cameraId, boolean enabled) {
            if (torchCameraId == null || !torchCameraId.equals(cameraId) || !isAdded()) {
                return;
            }
            requireActivity().runOnUiThread(() -> handleTorchStateChanged(enabled));
        }

        @Override
        public void onTorchModeUnavailable(@NonNull String cameraId) {
            if (torchCameraId == null || !torchCameraId.equals(cameraId) || !isAdded()) {
                return;
            }
            requireActivity().runOnUiThread(() -> handleTorchStateChanged(false));
        }
    };
    private final Runnable sosRunnable = new Runnable() {
        @Override
        public void run() {
            if (!sosModeOn) {
                return;
            }
            setTorchEnabledInternal(!sosFlashState);
            sosHandler.postDelayed(this, 350);
        }
    };
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                return;
            }
            handleBatteryLevelChanged(intent);
        }
    };
    private final Runnable timerOffRunnable = new Runnable() {
        @Override
        public void run() {
            timerActive = false;
            timerEndAtMs = 0L;
            timerHandler.removeCallbacks(timerTickRunnable);
            setTorchEnabledInternal(false);
            isTorchOn = false;
            updatePowerUi();
            updateTimerCountdownText(0L);
            txtStatus.setText("Flashlight is OFF");
            txtStatus.setTextColor(Color.parseColor("#9AA7BD"));
            Toast.makeText(requireContext(), "Timer finished", Toast.LENGTH_SHORT).show();
        }
    };
    private final Runnable timerTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!timerActive) {
                return;
            }
            long remainingMs = Math.max(0L, timerEndAtMs - System.currentTimeMillis());
            updateTimerCountdownText(remainingMs);
            if (remainingMs > 0L) {
                timerHandler.postDelayed(this, 1000L);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_light, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        powerCircle = view.findViewById(R.id.powerCircle);
        cardTimer = view.findViewById(R.id.cardTimer);
        cardSOS = view.findViewById(R.id.cardSOS);
        powerContent = view.findViewById(R.id.powerContent);
        powerGlow = view.findViewById(R.id.powerGlow);
        imgPower = view.findViewById(R.id.imgPower);
        txtPower = view.findViewById(R.id.txtPower);
        txtStatus = view.findViewById(R.id.txtStatus);
        txtTimerLabel = view.findViewById(R.id.txtTimerLabel);
        brightnessSlider = view.findViewById(R.id.brightnessSeek);
        timerOverlay = view.findViewById(R.id.timerOverlay);
        etMinutes = view.findViewById(R.id.etMinutes);
        etSeconds = view.findViewById(R.id.etSeconds);
        btnTimerCancel = view.findViewById(R.id.btnTimerCancel);
        btnTimerStart = view.findViewById(R.id.btnTimerStart);
        txtTimerCountdown = view.findViewById(R.id.txtTimerCountdown);
        preferences = AppPreferences.get(requireContext());
        brightnessSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                desiredTorchStrength = Math.max(1, progress + 1);
                if (isTorchOn) {
                    applyTorchStrength();
                } else if (!brightnessControlSupported && !showedBrightnessUnsupportedToast) {
                    showedBrightnessUnsupportedToast = true;
                    Toast.makeText(requireContext(),
                            "Brightness control needs Android 13+ and supported hardware",
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        initTorchSupport();
        handleAutoOnAtLaunch();
        updatePowerUi();
        updateSosUi();

        View.OnClickListener powerClickListener = v -> {
            playClickSound();
            toggleTorch();
        };
        powerCircle.setOnClickListener(powerClickListener);
        powerContent.setOnClickListener(powerClickListener);
        cardSOS.setOnClickListener(v -> {
            playClickSound();
            toggleSosMode();
        });
        cardTimer.setOnClickListener(v -> {
            playClickSound();
            onTimerCardClicked();
        });
        btnTimerCancel.setOnClickListener(v -> hideTimerOverlay());
        btnTimerStart.setOnClickListener(v -> {
            playClickSound();
            startTimerFromInput();
        });
        updateTimerButtonUi();
    }

    private void playClickSound() {
        if (!isAdded()) {
            return;
        }
        if (!preferences.getBoolean(AppPreferences.KEY_SOUND_EFFECTS, true)) {
            return;
        }

        MediaPlayer mediaPlayer = MediaPlayer.create(requireContext(), R.raw.sound);
        if (mediaPlayer == null) {
            return;
        }

        mediaPlayer.setOnCompletionListener(MediaPlayer::release);
        mediaPlayer.setOnErrorListener((mp, what, extra) -> {
            mp.release();
            return true;
        });
        mediaPlayer.start();
    }

    private void initTorchSupport() {
        Context context = requireContext();
        if (!context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            txtStatus.setText("Flashlight not available");
            powerCircle.setAlpha(0.5f);
            powerCircle.setEnabled(false);
            return;
        }

        cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager == null) {
            txtStatus.setText("Flashlight unavailable");
            powerCircle.setAlpha(0.5f);
            powerCircle.setEnabled(false);
            return;
        }

        try {
            for (String cameraId : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                Boolean flashAvailable = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING);

                if (Boolean.TRUE.equals(flashAvailable)
                        && (lensFacing == null || lensFacing == CameraCharacteristics.LENS_FACING_BACK)) {
                    torchCameraId = cameraId;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Integer maximumLevel = characteristics.get(
                                CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                        if (maximumLevel != null && maximumLevel > 1) {
                            maxTorchStrength = maximumLevel;
                            brightnessControlSupported = true;
                        }
                    }
                    break;
                }
            }
        } catch (CameraAccessException e) {
            torchCameraId = null;
        }

        if (torchCameraId == null) {
            txtStatus.setText("Flashlight not available");
            powerCircle.setAlpha(0.5f);
            powerCircle.setEnabled(false);
            brightnessSlider.setEnabled(false);
        } else if (brightnessControlSupported) {
            brightnessSlider.setMax(maxTorchStrength - 1);
            brightnessSlider.setProgress(desiredTorchStrength - 1);
        } else {
            brightnessSlider.setMax(10);
            brightnessSlider.setProgress(0);
        }
    }

    private void toggleTorch() {
        if (sosModeOn) {
            stopSosMode();
        }

        if (torchCameraId == null || cameraManager == null) {
            Toast.makeText(requireContext(), "Flashlight not available", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingSosStart = false;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
            return;
        }

        try {
            if (isTorchOn) {
                cancelActiveTimer();
                disableTorch();
                isTorchOn = false;
            } else {
                enableTorch();
                isTorchOn = true;
            }
            updatePowerUi();
        } catch (CameraAccessException | SecurityException e) {
            isTorchOn = false;
            updatePowerUi();
            Toast.makeText(requireContext(), "Failed to control flashlight", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleAutoOnAtLaunch() {
        if (!preferences.getBoolean(AppPreferences.KEY_AUTO_ON_AT_LAUNCH, false)) {
            return;
        }
        if (isTorchOn || torchCameraId == null || cameraManager == null) {
            return;
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingAutoLaunch = true;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
            return;
        }

        enableTorchWithoutThrowing();
        isTorchOn = true;
        updatePowerUi();
    }

    private void showTimerOverlay() {
        if (timerOverlay != null) {
            timerOverlay.setVisibility(View.VISIBLE);
        }
        updateTimerCountdownText(timerActive ? Math.max(0L, timerEndAtMs - System.currentTimeMillis()) : 0L);
    }

    private void onTimerCardClicked() {
        if (timerActive) {
            stopTimerFromButton();
        } else {
            showTimerOverlay();
        }
    }

    private void hideTimerOverlay() {
        if (timerOverlay != null) {
            timerOverlay.setVisibility(View.GONE);
        }
    }

    private void startTimerFromInput() {
        int minutes = parseSafe(etMinutes);
        int seconds = parseSafe(etSeconds);

        if (seconds > 59 || minutes > 60 || (minutes == 60 && seconds > 0)) {
            Toast.makeText(requireContext(), "Enter a time up to 60:00", Toast.LENGTH_SHORT).show();
            return;
        }

        long totalSeconds = minutes * 60L + seconds;
        if (totalSeconds <= 0) {
            Toast.makeText(requireContext(), "Enter a valid time", Toast.LENGTH_SHORT).show();
            return;
        }

        long durationMs = totalSeconds * 1000L;
        if (torchCameraId == null || cameraManager == null) {
            Toast.makeText(requireContext(), "Flashlight not available", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingTimerDurationMs = durationMs;
            pendingSosStart = false;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
            return;
        }

        startTimerFlash(durationMs);
    }

    private int parseSafe(EditText editText) {
        if (editText == null || editText.getText() == null) {
            return 0;
        }
        String value = editText.getText().toString().trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void startTimerFlash(long durationMs) {
        if (sosModeOn) {
            stopSosMode();
        }

        cancelActiveTimer();
        hideTimerOverlay();

        enableTorchWithoutThrowing();
        isTorchOn = true;
        timerActive = true;
        timerEndAtMs = System.currentTimeMillis() + durationMs;
        updateTimerButtonUi();
        updatePowerUi();
        updateTimerCountdownText(durationMs);
        txtStatus.setText(formatStatusRemaining(durationMs));
        txtStatus.setTextColor(Color.parseColor("#B9C6DB"));
        timerHandler.removeCallbacks(timerTickRunnable);
        timerHandler.post(timerTickRunnable);
        timerHandler.postDelayed(timerOffRunnable, durationMs);
    }

    private void stopTimerFromButton() {
        cancelActiveTimer();
        disableTorchWithoutThrowing();
        isTorchOn = false;
        updatePowerUi();
        txtStatus.setText("Flashlight is OFF");
        txtStatus.setTextColor(Color.parseColor("#9AA7BD"));
    }

    private void cancelActiveTimer() {
        timerActive = false;
        timerEndAtMs = 0L;
        pendingTimerDurationMs = 0L;
        timerHandler.removeCallbacks(timerTickRunnable);
        timerHandler.removeCallbacks(timerOffRunnable);
        updateTimerCountdownText(0L);
        updateTimerButtonUi();
    }

    private void updateTimerCountdownText(long remainingMs) {
        if (txtTimerCountdown == null) {
            return;
        }

        if (!timerActive || remainingMs <= 0L) {
            txtTimerCountdown.setVisibility(View.GONE);
            return;
        }

        long totalSeconds = (remainingMs + 999L) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        txtTimerCountdown.setText(String.format("%02d:%02d left", minutes, seconds));
        txtStatus.setText(formatStatusRemaining(remainingMs));
        txtStatus.setTextColor(Color.parseColor("#B9C6DB"));
        txtTimerCountdown.setVisibility(View.VISIBLE);
    }

    private String formatStatusRemaining(long remainingMs) {
        long totalSeconds = (remainingMs + 999L) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format("Timer: %02d:%02d left", minutes, seconds);
    }

    private void updateTimerButtonUi() {
        if (txtTimerLabel == null) {
            return;
        }
        txtTimerLabel.setText(timerActive ? "Stop" : "Timer");
    }

    private void toggleSosMode() {
        if (sosModeOn) {
            stopSosMode();
            return;
        }

        if (torchCameraId == null || cameraManager == null) {
            Toast.makeText(requireContext(), "Flashlight not available", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingSosStart = true;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA_PERMISSION);
            return;
        }

        startSosMode();
    }

    private void startSosMode() {
        sosModeOn = true;
        sosFlashState = false;
        isTorchOn = false;
        updatePowerUi();
        updateSosUi();
        txtStatus.setText("SOS mode is ON");
        txtStatus.setTextColor(Color.parseColor("#B9C6DB"));
        sosHandler.removeCallbacks(sosRunnable);
        sosHandler.post(sosRunnable);
    }

    private void stopSosMode() {
        sosModeOn = false;
        sosHandler.removeCallbacks(sosRunnable);
        disableTorchWithoutThrowing();
        isTorchOn = false;
        updatePowerUi();
        updateSosUi();
    }

    private void updateSosUi() {
        if (cardSOS == null) {
            return;
        }
        cardSOS.setCardBackgroundColor(Color.parseColor(sosModeOn ? "#FFD76A" : "#13213B"));
    }

    private void handleTorchStateChanged(boolean enabled) {
        boolean changed = isTorchOn != enabled;
        isTorchOn = enabled;

        if (sosModeOn) {
            sosFlashState = enabled;
            updatePowerUi();
            updateSosUi();
            if (!enabled && txtStatus != null) {
                txtStatus.setText("SOS mode is ON");
                txtStatus.setTextColor(Color.parseColor("#B9C6DB"));
            }
            return;
        }

        if (!enabled) {
            sosFlashState = false;
            if (timerActive) {
                cancelActiveTimer();
            }
        }

        updatePowerUi();
        if (changed && !enabled && txtStatus != null) {
            txtStatus.setText("Flashlight is OFF");
            txtStatus.setTextColor(Color.parseColor("#9AA7BD"));
        }
    }

    private void setTorchEnabledInternal(boolean enabled) {
        if (cameraManager == null || torchCameraId == null) {
            return;
        }
        try {
            if (enabled) {
                enableTorch();
            } else {
                disableTorch();
            }
            sosFlashState = enabled;
        } catch (CameraAccessException | SecurityException ignored) {
        }
    }

    private void enableTorch() throws CameraAccessException {
        if (shouldUseForegroundTorchService()) {
            ContextCompat.startForegroundService(
                    requireContext(),
                    TorchForegroundService.createStartIntent(requireContext(), desiredTorchStrength)
            );
            return;
        }

        if (brightnessControlSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            cameraManager.turnOnTorchWithStrengthLevel(torchCameraId, desiredTorchStrength);
        } else {
            cameraManager.setTorchMode(torchCameraId, true);
        }
    }

    private void disableTorch() throws CameraAccessException {
        if (shouldUseForegroundTorchService()) {
            requireContext().startService(TorchForegroundService.createStopIntent(requireContext()));
            return;
        }
        cameraManager.setTorchMode(torchCameraId, false);
    }

    private void enableTorchWithoutThrowing() {
        try {
            enableTorch();
        } catch (CameraAccessException | SecurityException ignored) {
        }
    }

    private void disableTorchWithoutThrowing() {
        try {
            disableTorch();
        } catch (CameraAccessException | SecurityException ignored) {
        }
    }

    private boolean shouldUseForegroundTorchService() {
        return preferences != null
                && preferences.getBoolean(AppPreferences.KEY_KEEP_FLASHLIGHT_ON_LOCK, false)
                && !sosModeOn;
    }

    private void applyTorchStrength() {
        if (!brightnessControlSupported || cameraManager == null || torchCameraId == null) {
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }

        try {
            cameraManager.turnOnTorchWithStrengthLevel(torchCameraId, desiredTorchStrength);
        } catch (CameraAccessException | SecurityException e) {
            Toast.makeText(requireContext(), "Failed to change brightness", Toast.LENGTH_SHORT).show();
        }
    }

    private void updatePowerUi() {
        if (powerCircle == null || powerContent == null || powerGlow == null
                || imgPower == null || txtPower == null || txtStatus == null) {
            return;
        }

        if (isTorchOn) {
            powerCircle.setCardBackgroundColor(Color.TRANSPARENT);
            powerContent.setBackgroundColor(Color.parseColor("#FFD76A"));
            powerGlow.setVisibility(View.VISIBLE);
            imgPower.setColorFilter(Color.parseColor("#16223A"));
            txtPower.setTextColor(Color.parseColor("#6D7587"));
            txtStatus.setText("Flashlight is ON");
            txtStatus.setTextColor(Color.parseColor("#B9C6DB"));
        } else {
            powerCircle.setCardBackgroundColor(Color.TRANSPARENT);
            powerContent.setBackgroundColor(Color.parseColor("#1E2B44"));
            powerGlow.setVisibility(View.GONE);
            imgPower.setColorFilter(Color.parseColor("#B0B9C8"));
            txtPower.setTextColor(Color.parseColor("#9AA7BD"));
            txtStatus.setText("Flashlight is OFF");
            txtStatus.setTextColor(Color.parseColor("#9AA7BD"));
        }
    }

    @Override
    public void onPause() {
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        unregisterTorchCallback();
        timerHandler.removeCallbacks(timerTickRunnable);
        timerHandler.removeCallbacks(timerOffRunnable);
        sosHandler.removeCallbacks(sosRunnable);
        boolean finishing = getActivity() != null && getActivity().isFinishing();
        if (finishing && sosModeOn) {
            stopSosMode();
        }
        if (finishing && isTorchOn) {
            switchTorchOff();
        }
        super.onDestroyView();
    }

    private void switchTorchOff() {
        if (cameraManager == null || torchCameraId == null) {
            return;
        }

        cancelActiveTimer();
        try {
            disableTorch();
        } catch (CameraAccessException | SecurityException ignored) {
        } finally {
            isTorchOn = false;
            updatePowerUi();
        }
    }

    private void handleBatteryLevelChanged(Intent intent) {
        int level = intent.getIntExtra("level", -1);
        int scale = intent.getIntExtra("scale", -1);
        if (level < 0 || scale <= 0) {
            return;
        }

        int percentage = (int) ((level * 100f) / scale);
        if (percentage > 10) {
            lowBatteryAutoOffTriggered = false;
            return;
        }

        boolean autoOffEnabled = preferences.getBoolean(AppPreferences.KEY_LOW_BATTERY_AUTO_OFF, true);
        if (!autoOffEnabled || lowBatteryAutoOffTriggered) {
            return;
        }
        if (!isTorchOn && !sosModeOn) {
            return;
        }

        lowBatteryAutoOffTriggered = true;
        if (sosModeOn) {
            stopSosMode();
        }
        if (timerActive) {
            cancelActiveTimer();
        }
        disableTorchWithoutThrowing();
        isTorchOn = false;
        updatePowerUi();
        txtStatus.setText("Flashlight turned OFF (Battery 10%)");
        txtStatus.setTextColor(Color.parseColor("#9AA7BD"));
        Toast.makeText(requireContext(),
                "Flashlight turned off due to low battery",
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onStart() {
        super.onStart();
        registerTorchCallback();
        if (batteryReceiverRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        requireContext().registerReceiver(batteryReceiver, filter);
        batteryReceiverRegistered = true;
    }

    @Override
    public void onStop() {
        if (batteryReceiverRegistered) {
            requireContext().unregisterReceiver(batteryReceiver);
            batteryReceiverRegistered = false;
        }
        super.onStop();
    }

    private void registerTorchCallback() {
        if (torchCallbackRegistered || cameraManager == null) {
            return;
        }
        try {
            cameraManager.registerTorchCallback(torchCallback, new Handler(Looper.getMainLooper()));
            torchCallbackRegistered = true;
        } catch (SecurityException ignored) {
        }
    }

    private void unregisterTorchCallback() {
        if (!torchCallbackRegistered || cameraManager == null) {
            return;
        }
        cameraManager.unregisterTorchCallback(torchCallback);
        torchCallbackRegistered = false;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (pendingAutoLaunch) {
                    pendingAutoLaunch = false;
                    setTorchEnabledInternal(true);
                    isTorchOn = true;
                    updatePowerUi();
                } else if (pendingSosStart) {
                    pendingSosStart = false;
                    startSosMode();
                } else if (pendingTimerDurationMs > 0L) {
                    long duration = pendingTimerDurationMs;
                    pendingTimerDurationMs = 0L;
                    startTimerFlash(duration);
                } else {
                    toggleTorch();
                }
            } else {
                pendingAutoLaunch = false;
                pendingSosStart = false;
                pendingTimerDurationMs = 0L;
                Toast.makeText(requireContext(), "Camera permission is required", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
