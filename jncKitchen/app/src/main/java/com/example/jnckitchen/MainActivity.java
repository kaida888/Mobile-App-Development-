package com.example.jnckitchen;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.jnckitchen.notifications.MyFirebaseMessagingService;
import com.example.jnckitchen.notifications.NotificationCenter;
import com.example.jnckitchen.notifications.NotificationHelper;
import com.example.jnckitchen.notifications.CleaningReminderWorker;
import com.example.jnckitchen.notifications.ExpiryReminderWorker;
import com.example.jnckitchen.ui.common.FullScreen;
import com.example.jnckitchen.ui.common.PlaceholderFragment;
import com.example.jnckitchen.ui.cook.CookFragment;
import com.example.jnckitchen.ui.fridge.FridgeFragment;
import com.example.jnckitchen.ui.house.HouseFragment;
import com.example.jnckitchen.ui.shop.ShopFragment;
import com.example.jnckitchen.ui.home.HomeFragment;
import com.example.jnckitchen.ui.home.NotificationsFragment;
import com.example.jnckitchen.ui.house.ChatFragment;
import com.example.jnckitchen.ui.house.CleaningFragment;
import com.example.jnckitchen.ui.shop.SplitFragment;
import com.example.jnckitchen.notifications.Destinations;

public class MainActivity extends AppCompatActivity {

    private static final int[] TAB_IDS = {R.id.tab_home, R.id.tab_fridge, R.id.tab_cook, R.id.tab_shop, R.id.tab_house};
    private static final String[] TAB_TITLES = {"Home", "Fridge", "Cook", "Shop", "House"};
    public static final int FRIDGE_TAB = 1;
    public static final int COOK_TAB = 2;
    public static final int HOUSE_TAB = 4;
    private static final int SHOP_TAB = 3;
    private static final int HOME_TAB = 0;
    private static final String KEY_TAB = "current_tab";

    private int currentTab = HOME_TAB;

    // NEW: This asks the user for the notification permission. (only needed on Android 13+)
    // (if the user says no, the app still works, it just doesn't show notifications)
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Dark status bar icons, because this app always has a light look.
        EdgeToEdge.enable(this,
                SystemBarStyle.Companion.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.Companion.light(Color.TRANSPARENT, Color.TRANSPARENT));
        setContentView(R.layout.activity_main);
        // The green tab bar reaches the screen edges, so it pads its tabs instead of the whole page.
        View tabBar = findViewById(R.id.tab_bar);
        View tabRow = findViewById(R.id.tab_row);
        View container = findViewById(R.id.main_container);
        int tabRowStart = tabRow.getPaddingStart();
        int tabRowEnd = tabRow.getPaddingEnd();
        int tabRowBottom = tabRow.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            boolean hasTabs = tabBar.getVisibility() == View.VISIBLE;
            v.setPadding(0, bars.top, 0, 0);
            container.setPadding(bars.left, 0, bars.right, hasTabs ? 0 : bars.bottom);
            tabRow.setPadding(tabRowStart + bars.left, tabRow.getPaddingTop(), tabRowEnd + bars.right, tabRowBottom + bars.bottom);
            return insets;
        });

        for (int i = 0; i < TAB_IDS.length; i++) {
            int index = i;
            findViewById(TAB_IDS[i]).setOnClickListener(v -> selectTab(index));
        }
        getSupportFragmentManager().addOnBackStackChangedListener(this::updateTabBar);

        if (savedInstanceState == null) {
            selectTab(HOME_TAB);
        } else {
            currentTab = savedInstanceState.getInt(KEY_TAB, HOME_TAB);
            highlightTab();
            updateTabBar();
        }

        // NEW: This sets up the notifications when the app starts.
        setUpNotifications();

        // NEW: This checks if the app was opened by tapping a notification.
        handleNotificationTap(getIntent());
    }

    // NEW: This runs when a notification is tapped while the app is already open.
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleNotificationTap(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, currentTab);
    }

    // This opens a tab and closes any screens that were open on top of the old one.
    public void selectTab(int index) {
        currentTab = index;
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.main_container, screenFor(index))
                .commit();
        highlightTab();
        findViewById(R.id.tab_bar).setVisibility(View.VISIBLE);
        ViewCompat.requestApplyInsets(findViewById(R.id.main));
    }

    // TODO: return the real screens here as they get built.
    private Fragment screenFor(int index) {
        if (index == FRIDGE_TAB) return new FridgeFragment();
        if (index == COOK_TAB) return new CookFragment();
        if (index == HOUSE_TAB) return new HouseFragment();
        if (index == SHOP_TAB) return new ShopFragment();
        if (index == HOME_TAB) return new HomeFragment();
        return PlaceholderFragment.newInstance(TAB_TITLES[index]);
    }

    // This lifts the selected tab and gives it the yellow background.
    private void highlightTab() {
        float density = getResources().getDisplayMetrics().density;
        float lift = -8 * density;
        int shadow = (int) (4 * density);
        for (int i = 0; i < TAB_IDS.length; i++) {
            View tab = findViewById(TAB_IDS[i]);
            boolean selected = i == currentTab;
            tab.setBackgroundResource(selected ? R.drawable.bg_tab_on : 0);
            tab.setTranslationY(selected ? lift : 0);
            // The icon and name sit in the middle of the yellow part, above its shadow.
            tab.setPadding(0, 0, 0, selected ? shadow : 0);
        }
    }

    // This hides the tab bar on full screens, like Add item.
    private void updateTabBar() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.main_container);
        findViewById(R.id.tab_bar).setVisibility(current instanceof FullScreen ? View.GONE : View.VISIBLE);
        ViewCompat.requestApplyInsets(findViewById(R.id.main));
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

    // NEW: This opens the right screen when a notification is tapped, and marks it as read.
    // destination is like "fridge", "cleaning", "split" or "home". (see Destinations)
    // This opens the screen for a notification, like the Fridge tab for "fridge".
    public void openDestination(String destination) {
        switch (destination) {
            case Destinations.FRIDGE: selectTab(FRIDGE_TAB); break;
            case Destinations.COOK: selectTab(COOK_TAB); break;
            case Destinations.SHOP: selectTab(SHOP_TAB); break;
            case Destinations.SPLIT: selectTab(SHOP_TAB); openOnTop(new SplitFragment()); break;
            case Destinations.CLEANING: selectTab(HOUSE_TAB); openOnTop(new CleaningFragment()); break;
            case Destinations.CHAT: selectTab(HOUSE_TAB); openOnTop(new ChatFragment()); break;
            case Destinations.NOTIFICATIONS: selectTab(HOME_TAB); openOnTop(new NotificationsFragment()); break;
            default: selectTab(HOME_TAB);
        }
    }

    // This opens a screen on top of the current tab, so Back returns to the tab.
    private void openOnTop(Fragment screen) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.main_container, screen)
                .addToBackStack(null)
                .commit();
    }

    private void handleNotificationTap(Intent intent) {
        String destination = NotificationCenter.INSTANCE.handleTap(intent);
        if (destination == null) return;

        openDestination(destination);
    }
}