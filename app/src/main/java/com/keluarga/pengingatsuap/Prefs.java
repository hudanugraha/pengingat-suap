package com.keluarga.pengingatsuap;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Pengaturan dan penghitung suapan yang disimpan di HP. */
final class Prefs {
    static final int STEP_SECONDS = 15;
    static final int MIN_SECONDS = 15;
    static final int MAX_SECONDS = 10 * 60;

    private static final String NAME = "pengingat";
    private static final String KEY_INTERVAL_OLD = "interval_menit";
    private static final String KEY_INTERVAL = "interval_detik";
    private static final String KEY_PAUSE = "jeda_video";
    private static final String KEY_SOUND = "bunyi_getar";
    private static final String KEY_COUNT = "jumlah_suap";
    private static final String KEY_COUNT_DATE = "tanggal_suap";

    private final SharedPreferences sp;

    Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    int intervalSeconds() {
        // Versi lama menyimpan menit; dipakai sebagai nilai awal kalau ada.
        int fallback = sp.getInt(KEY_INTERVAL_OLD, 2) * 60;
        return sp.getInt(KEY_INTERVAL, fallback);
    }

    void setIntervalSeconds(int seconds) {
        int clamped = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, seconds));
        sp.edit().putInt(KEY_INTERVAL, clamped).apply();
    }

    /** Contoh: "45 detik", "2 menit", "1 mnt 15 dtk". */
    static String formatInterval(int seconds) {
        int m = seconds / 60;
        int s = seconds % 60;
        if (m == 0) return s + " detik";
        if (s == 0) return m + " menit";
        return m + " mnt " + s + " dtk";
    }

    boolean pauseVideo() {
        return sp.getBoolean(KEY_PAUSE, true);
    }

    void setPauseVideo(boolean value) {
        sp.edit().putBoolean(KEY_PAUSE, value).apply();
    }

    boolean soundAndVibrate() {
        return sp.getBoolean(KEY_SOUND, true);
    }

    void setSoundAndVibrate(boolean value) {
        sp.edit().putBoolean(KEY_SOUND, value).apply();
    }

    /** Jumlah suapan hari ini; otomatis kembali ke 0 saat ganti hari. */
    int todayCount() {
        if (!today().equals(sp.getString(KEY_COUNT_DATE, ""))) return 0;
        return sp.getInt(KEY_COUNT, 0);
    }

    void addBite() {
        sp.edit().putString(KEY_COUNT_DATE, today()).putInt(KEY_COUNT, todayCount() + 1).apply();
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
}
