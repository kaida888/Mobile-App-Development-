package com.example.jnckitchen;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.jnckitchen.notifications.MyFirebaseMessagingService;
import com.example.jnckitchen.notifications.NotificationHelper;
import com.example.jnckitchen.notifications.CleaningReminderWorker;
import com.example.jnckitchen.notifications.ExpiryReminderWorker;

public class MainActivity extends AppCompatActivity {

    // NEW: This asks the user for the notification permission. (only needed on Android 13+)
    // (if the user says no, the app still works, it just doesn't show notifications)
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // NEW: This sets up the notifications when the app starts.
        setUpNotifications();
    }

    // NEW: This creates the notification channel, asks for permission, and saves the token.
    private void setUpNotifications() {
        NotificationHelper.INSTANCE.createChannel(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !NotificationHelper.INSTANCE.hasPermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }

        MyFirebaseMessagingService.Companion.fetchAndSaveToken();

        // NEW: This plans the daily cleaning check (9 AM, only reminds on the cleaning day).
        CleaningReminderWorker.Companion.schedule(this);

        // NEW: This plans the daily expiry check (around 9 AM).
        ExpiryReminderWorker.Companion.schedule(this);
    }
}