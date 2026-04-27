package com.yasiru.flashlight;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class TorchForegroundService extends Service {
    public static final String ACTION_START_TORCH = "com.yasiru.flashlight.action.START_TORCH";
    public static final String ACTION_STOP_TORCH = "com.yasiru.flashlight.action.STOP_TORCH";
    public static final String EXTRA_TORCH_STRENGTH = "extra_torch_strength";

    private static final String CHANNEL_ID = "torch_foreground_channel";
    private static final int NOTIFICATION_ID = 1002;

    private CameraManager cameraManager;
    private String torchCameraId;
    private boolean brightnessControlSupported = false;
    private boolean torchCallbackRegistered = false;

    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(@NonNull String cameraId, boolean enabled) {
            if (torchCameraId == null || !torchCameraId.equals(cameraId)) {
                return;
            }
            if (!enabled) {
                stopSelf();
            }
        }

        @Override
        public void onTorchModeUnavailable(@NonNull String cameraId) {
            if (torchCameraId == null || !torchCameraId.equals(cameraId)) {
                return;
            }
            stopSelf();
        }
    };

    public static Intent createStartIntent(Context context, int strength) {
        Intent intent = new Intent(context, TorchForegroundService.class);
        intent.setAction(ACTION_START_TORCH);
        intent.putExtra(EXTRA_TORCH_STRENGTH, strength);
        return intent;
    }

    public static Intent createStopIntent(Context context) {
        Intent intent = new Intent(context, TorchForegroundService.class);
        intent.setAction(ACTION_STOP_TORCH);
        return intent;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        initTorchSupport();
        createNotificationChannel();
        registerTorchCallback();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP_TORCH.equals(action)) {
            stopTorch();
            stopForegroundAndSelf();
            return START_NOT_STICKY;
        }

        if (!ACTION_START_TORCH.equals(action) || torchCameraId == null || cameraManager == null) {
            stopForegroundAndSelf();
            return START_NOT_STICKY;
        }

        int strength = Math.max(1, intent.getIntExtra(EXTRA_TORCH_STRENGTH, 1));
        startInForeground();
        if (!enableTorch(strength)) {
            stopForegroundAndSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterTorchCallback();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void initTorchSupport() {
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            return;
        }

        cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager == null) {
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
                        brightnessControlSupported = maximumLevel != null && maximumLevel > 1;
                    }
                    break;
                }
            }
        } catch (CameraAccessException ignored) {
            torchCameraId = null;
        }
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

    private void startInForeground() {
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(getString(R.string.fg_service_title))
                .setContentText(getString(R.string.fg_service_text))
                .setOngoing(true)
                .setSilent(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private boolean enableTorch(int strength) {
        if (cameraManager == null || torchCameraId == null) {
            return false;
        }
        try {
            if (brightnessControlSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cameraManager.turnOnTorchWithStrengthLevel(torchCameraId, strength);
            } else {
                cameraManager.setTorchMode(torchCameraId, true);
            }
            return true;
        } catch (CameraAccessException | SecurityException e) {
            return false;
        }
    }

    private void stopTorch() {
        if (cameraManager == null || torchCameraId == null) {
            return;
        }
        try {
            cameraManager.setTorchMode(torchCameraId, false);
        } catch (CameraAccessException | SecurityException ignored) {
        }
    }

    private void stopForegroundAndSelf() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.fg_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription(getString(R.string.fg_service_channel_desc));

        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(channel);
        }
    }
}
