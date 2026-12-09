package com.keluarga.pengingatsuap;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.ImageDecoder;
import android.graphics.PixelFormat;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.airbnb.lottie.LottieAnimationView;

import java.io.IOException;
import java.util.Random;

/**
 * Berjalan di background selama sesi makan. Setiap N menit menampilkan popup
 * layar penuh di atas aplikasi lain (misalnya YouTube) yang baru hilang setelah
 * tombol "SUDAH DISUAP" ditekan.
 */
public class ReminderService extends Service {

    static volatile boolean isRunning = false;

    private static final String CHANNEL_ID = "pengingat_berjalan";
    private static final int NOTIF_ID = 1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable showReminder = this::showPopup;

    private Prefs prefs;
    private WindowManager windowManager;
    private AudioManager audioManager;
    private View popupView;
    private boolean pausedByUs = false;

    private static final String ANIM_DIR = "animasi";
    private final Random random = new Random();
    private String lastAnimation = null;
    private AnimatedImageDrawable gifDrawable;

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notification);
        }
        isRunning = true;

        // Mulai (atau mulai ulang) hitungan mundur, kecuali popup sedang tampil.
        if (popupView == null) scheduleNext();
        return START_STICKY;
    }

    private void scheduleNext() {
        handler.removeCallbacks(showReminder);
        long delayMs = prefs.intervalSeconds() * 1000L;
        handler.postAtTime(showReminder, SystemClock.uptimeMillis() + delayMs);
    }

    // ---------------------------------------------------------------- popup

    private void showPopup() {
        if (popupView != null) return;
        if (!android.provider.Settings.canDrawOverlays(this)) {
            // Izin dicabut di tengah jalan: coba lagi di putaran berikutnya.
            scheduleNext();
            return;
        }

        pausedByUs = false;
        if (prefs.pauseVideo() && audioManager.isMusicActive()) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE);
            pausedByUs = true;
        }

        Context themed = new ContextThemeWrapper(this, R.style.AppTheme);
        BackBlockingLayout root = new BackBlockingLayout(themed);
        LayoutInflater.from(themed).inflate(R.layout.overlay_reminder, root, true);
        root.findViewById(R.id.btnDone).setOnClickListener(v -> onBiteDone());
        playRandomAnimation(root);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        windowManager.addView(root, lp);
        popupView = root;
        root.requestFocus();

        if (prefs.soundAndVibrate()) playAlert();
    }

    /** Memutar satu animasi acak dari assets/animasi, tidak sama dengan yang terakhir. */
    private void playRandomAnimation(View root) {
        LottieAnimationView anim = root.findViewById(R.id.anim);
        View fallback = root.findViewById(R.id.imgFallback);
        anim.setFailureListener(error -> {
            anim.setVisibility(View.GONE);
            fallback.setVisibility(View.VISIBLE);
        });

        String[] files;
        try {
            files = getAssets().list(ANIM_DIR);
        } catch (IOException e) {
            files = null;
        }
        if (files != null) {
            files = java.util.Arrays.stream(files)
                    .filter(f -> f.matches("(?i).+\\.(json|gif|webp)$"))
                    .toArray(String[]::new);
        }
        if (files == null || files.length == 0) {
            anim.setVisibility(View.GONE);
            fallback.setVisibility(View.VISIBLE);
            return;
        }

        String pick = files[random.nextInt(files.length)];
        if (files.length > 1) {
            while (pick.equals(lastAnimation)) pick = files[random.nextInt(files.length)];
        }
        lastAnimation = pick;
        String path = ANIM_DIR + "/" + pick;

        if (pick.toLowerCase().endsWith(".json")) {
            anim.setAnimation(path);
            anim.playAnimation();
            return;
        }

        // GIF atau WebP animasi: diputar di kotak yang sama ukurannya.
        anim.setVisibility(View.GONE);
        ImageView img = root.findViewById(R.id.imgAnim);
        try {
            Drawable d = ImageDecoder.decodeDrawable(
                    ImageDecoder.createSource(getAssets(), path));
            img.setImageDrawable(d);
            img.setVisibility(View.VISIBLE);
            if (d instanceof AnimatedImageDrawable) {
                gifDrawable = (AnimatedImageDrawable) d;
                gifDrawable.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                gifDrawable.start();
            }
        } catch (IOException e) {
            fallback.setVisibility(View.VISIBLE);
        }
    }

    private void onBiteDone() {
        removePopup();
        prefs.addBite();
        if (pausedByUs) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY);
            pausedByUs = false;
        }
        scheduleNext();
    }

    private void removePopup() {
        if (gifDrawable != null) {
            gifDrawable.stop();
            gifDrawable = null;
        }
        if (popupView != null) {
            windowManager.removeView(popupView);
            popupView = null;
        }
    }

    private void sendMediaKey(int keyCode) {
        audioManager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
        audioManager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
    }

    private void playAlert() {
        // Bunyi diputar sedikit setelah video dijeda supaya terdengar jelas.
        handler.postDelayed(() -> {
            try {
                Ringtone tone = RingtoneManager.getRingtone(this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                if (tone != null) tone.play();
            } catch (Exception ignored) {
                // Bunyi bukan hal wajib; popup tetap tampil.
            }
        }, 300);

        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 200, 400}, -1));
        }
    }

    /** Wadah popup yang menelan tombol Back supaya popup tidak bisa ditutup. */
    private static class BackBlockingLayout extends FrameLayout {
        BackBlockingLayout(Context context) {
            super(context);
            setFocusableInTouchMode(true);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) return true;
            return super.dispatchKeyEvent(event);
        }
    }

    // --------------------------------------------------------- notifikasi

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_MIN);
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        PendingIntent openApp = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // "Berhenti" membuka aplikasi dan meminta PIN dulu, tidak langsung berhenti.
        PendingIntent stop = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class)
                        .putExtra(MainActivity.EXTRA_ASK_STOP, true)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_spoon)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText("Setiap " + Prefs.formatInterval(prefs.intervalSeconds()))
                .setContentIntent(openApp)
                .addAction(new Notification.Action.Builder(null, getString(R.string.notif_stop), stop).build())
                .setOngoing(true)
                .setShowWhen(false)
                .build();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        removePopup();
        isRunning = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
