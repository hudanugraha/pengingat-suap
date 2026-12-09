package com.keluarga.pengingatsuap;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Layar pengaturan untuk orang tua. */
public class MainActivity extends Activity {

    static final String EXTRA_ASK_STOP = "minta_berhenti";
    private static final String STOP_PIN = "1234";

    private Prefs prefs;
    private AlertDialog pinDialog;
    private TextView txtInterval;
    private TextView txtCount;
    private TextView txtStatus;
    private Button btnStart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);

        txtInterval = findViewById(R.id.txtInterval);
        txtCount = findViewById(R.id.txtCount);
        txtStatus = findViewById(R.id.txtStatus);
        btnStart = findViewById(R.id.btnStart);

        findViewById(R.id.btnMinus).setOnClickListener(v -> changeInterval(-Prefs.STEP_SECONDS));
        findViewById(R.id.btnPlus).setOnClickListener(v -> changeInterval(+Prefs.STEP_SECONDS));

        Switch swPause = findViewById(R.id.swPause);
        swPause.setChecked(prefs.pauseVideo());
        swPause.setOnCheckedChangeListener((b, checked) -> prefs.setPauseVideo(checked));

        Switch swSound = findViewById(R.id.swSound);
        swSound.setChecked(prefs.soundAndVibrate());
        swSound.setOnCheckedChangeListener((b, checked) -> prefs.setSoundAndVibrate(checked));

        btnStart.setOnClickListener(v -> {
            if (ReminderService.isRunning) {
                askPinThenStop();
            } else {
                startReminder();
            }
        });

        handleStopRequest(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleStopRequest(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /** Tombol "Berhenti" di notifikasi membuka layar ini dengan permintaan stop. */
    private void handleStopRequest(Intent intent) {
        if (intent != null && intent.getBooleanExtra(EXTRA_ASK_STOP, false)) {
            intent.removeExtra(EXTRA_ASK_STOP);
            if (ReminderService.isRunning) askPinThenStop();
        }
    }

    private void askPinThenStop() {
        if (pinDialog != null && pinDialog.isShowing()) return;

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint(R.string.pin_hint);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(24);
        FrameLayout box = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);

        pinDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.pin_title)
                .setMessage(R.string.pin_message)
                .setView(box)
                .setPositiveButton(R.string.stop, null)
                .setNegativeButton(R.string.pin_cancel, null)
                .create();
        pinDialog.setOnShowListener(d -> {
            input.requestFocus();
            pinDialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            // Dialog tetap terbuka kalau PIN salah.
            pinDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
                if (STOP_PIN.equals(input.getText().toString())) {
                    pinDialog.dismiss();
                    stopReminder();
                } else {
                    input.setText("");
                    input.setError(getString(R.string.pin_wrong));
                }
            });
        });
        pinDialog.show();
    }

    private void stopReminder() {
        stopService(new Intent(this, ReminderService.class));
        ReminderService.isRunning = false;
        refresh();
    }

    private void changeInterval(int deltaSeconds) {
        prefs.setIntervalSeconds(prefs.intervalSeconds() + deltaSeconds);
        refresh();
        if (ReminderService.isRunning) {
            // Terapkan interval baru langsung.
            startForegroundService(new Intent(this, ReminderService.class));
        }
    }

    private void startReminder() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.need_overlay, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        startForegroundService(new Intent(this, ReminderService.class));
        ReminderService.isRunning = true;
        refresh();
    }

    private void refresh() {
        txtInterval.setText(Prefs.formatInterval(prefs.intervalSeconds()));
        txtCount.setText(String.valueOf(prefs.todayCount()));
        boolean running = ReminderService.isRunning;
        btnStart.setText(running ? R.string.stop : R.string.start);
        btnStart.setBackgroundResource(running ? R.drawable.bg_button_stop : R.drawable.bg_button);
        txtStatus.setVisibility(running ? View.VISIBLE : View.GONE);
    }
}
