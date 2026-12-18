/*
 * This is the source code of Telegram for Android v. 1.3.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.messenger;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.text.TextUtils;

import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.telegram.ui.LaunchActivity;

import uz.unnarsx.cherrygram.core.configs.CherrygramCoreConfig;
import uz.unnarsx.cherrygram.core.helpers.CGResourcesHelper;

public class NotificationsService extends Service {

    private static final int NOTIFICATION_ID = 1390;
    private static final String CHANNEL_ID = "cgPush";

    private boolean timedOut;
    private boolean foregroundStartFailed;

    @Override
    public void onCreate() {
        super.onCreate();

        if (allowResidentNotification()) {
            try {
                startInForeground();
            } catch (Throwable e) {
                foregroundStartFailed = true;
                FileLog.e("Failed to start foreground", e);
                stopSelf();
                return;
            }
        }

        ApplicationLoader.postInitApplication();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (allowResidentNotification()) {
            try {
                startInForeground();
            } catch (Throwable e) {
                foregroundStartFailed = true;
                FileLog.e("Failed to start foreground", e);
                stopSelf(startId);
                return START_NOT_STICKY;
            }
        }
        return START_STICKY;
    }

    @Override
    public void onTimeout(int startId) {
        handleTimeout(startId, 0);
    }

    @Override
    public void onTimeout(int startId, int fgsType) {
        handleTimeout(startId, fgsType);
    }

    private void handleTimeout(int startId, int fgsType) {
        timedOut = true;
        FileLog.d("NotificationsService timeout, type = " + fgsType);
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable ignore) {
        }
        stopSelf(startId);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    public void onDestroy() {
        super.onDestroy();
        if (timedOut || foregroundStartFailed) {
            return;
        }
        SharedPreferences preferences = MessagesController.getGlobalNotificationsSettings();
        boolean pushServiceEnabled = preferences != null && (preferences.contains("pushService")
                ? preferences.getBoolean("pushService", true)
                : ApplicationLoader.shouldEnableBackgroundPush());
        if (pushServiceEnabled) {
            Intent intent = new Intent("org.telegram.start");
            intent.setPackage(getPackageName());
            sendBroadcast(intent);
        }
    }

    private String getPushServiceTitle() {
        try {
            String title = LocaleController.getString(R.string.CG_PushService);
            if (!TextUtils.isEmpty(title)) {
                return title;
            }
        } catch (Throwable ignore) {
        }
        try {
            return getString(R.string.CG_PushService);
        } catch (Throwable ignore) {
            return "Push Service";
        }
    }

    private void ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        try {
            NotificationChannelCompat channel = new NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(getPushServiceTitle())
                    .setLightsEnabled(false)
                    .setVibrationEnabled(false)
                    .setSound(null, null)
                    .build();
            if (CherrygramCoreConfig.isDevBuild()) FileLog.d("cgPush: Starting resident notification...");
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
            notificationManager.createNotificationChannel(channel);
        } catch (Throwable e) {
            FileLog.e("Failed to create cgPush notification channel", e);
        }
    }

    private void startInForeground() {
        timedOut = false;
        foregroundStartFailed = false;
        ensureNotificationChannel();

        Intent intent = new Intent(this, LaunchActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        int icon;
        try {
            icon = CGResourcesHelper.INSTANCE.getResidentNotificationIcon();
        } catch (Throwable ignore) {
            icon = R.drawable.notification;
        }

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(icon)
                .setShowWhen(false)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentText(getPushServiceTitle())
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(pendingIntent)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        if (CherrygramCoreConfig.isDevBuild()) FileLog.d("cgPush: Started foreground");
    }

    private boolean allowResidentNotification() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (CherrygramCoreConfig.INSTANCE.getResidentNotification() || ApplicationLoader.isStandaloneBuild());
    }

}
