package com.example.mall.ui.base;

import android.view.View;
import android.widget.LinearLayout;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import com.example.mall.R;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;

public abstract class Screen extends AppCompatActivity {
    private final com.example.mall.ui.shared.EdgePull edgePull = new com.example.mall.ui.shared.EdgePull();

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        edgePull.observe(getWindow().getDecorView(), event);
        return super.dispatchTouchEvent(event);
    }

    private long exitDeadline;
    private android.widget.Toast exitPrompt;

    protected void requireSecondBack() {
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                long now = android.os.SystemClock.elapsedRealtime();
                if (now < exitDeadline) {
                    exitPrompt.cancel();
                    finishAndRemoveTask();
                    return;
                }
                exitDeadline = now + 2000;
                exitPrompt = android.widget.Toast.makeText(Screen.this, "再按一次返回退出商城", android.widget.Toast.LENGTH_SHORT);
                exitPrompt.show();
            }
        });
    }

    protected void resetExit() {
        exitDeadline = 0;
        if (exitPrompt != null) exitPrompt.cancel();
    }

    @Override protected void onPause() {
        edgePull.cancel();
        resetExit();
        super.onPause();
    }

    protected void onKeyboard(boolean visible) {}

    protected int topInset(int top) { return top; }
    protected int bottomInset(int bottom, boolean keyboard) { return bottom; }

    private View banner;
    private ConnectivityManager connectivity;
    private boolean listening;
    private final ConnectivityManager.NetworkCallback observer = new ConnectivityManager.NetworkCallback() {
        @Override public void onLost(Network network) { updateConnection(); }
        @Override public void onAvailable(Network network) { updateConnection(); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) { updateConnection(); }
    };

    private void updateConnection() {
        if (!listening) return;
        NetworkCapabilities caps = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        boolean offline = caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        boolean limited = !offline && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        int visibility = offline || limited ? View.VISIBLE : View.GONE;
        if (visibility == View.VISIBLE) {
            var label = (android.widget.TextView) banner;
            String text = offline ? getString(R.string.offline_banner) : "网络可能无法上网，点此检查设置";
            if (!text.contentEquals(label.getText())) label.setText(text);
        }
        if (banner.getVisibility() != visibility) {
            banner.setVisibility(visibility);
            ViewCompat.requestApplyInsets((View) banner.getParent());
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (banner == null) return;
        connectivity = getSystemService(ConnectivityManager.class);
        if (connectivity == null) return;
        connectivity.registerDefaultNetworkCallback(observer, new android.os.Handler(getMainLooper()));
        listening = true;
        updateConnection();
    }

    @Override protected void onStop() {
        if (listening) {
            listening = false;
            connectivity.unregisterNetworkCallback(observer);
        }
        super.onStop();
    }

    protected void content(View root) {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        // Extend the toolbar and fixed action bar surfaces under transparent system bars.
        LinearLayout surface = new LinearLayout(this);
        surface.setOrientation(LinearLayout.VERTICAL);
        banner = getLayoutInflater().inflate(R.layout.network_banner, surface, false);
        banner.setOnClickListener(v -> {
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));
            } catch (android.content.ActivityNotFoundException unavailable) {
                android.widget.Toast.makeText(this, "请在系统设置中打开无线网络或移动数据", android.widget.Toast.LENGTH_LONG).show();
            }
        });
        surface.addView(banner);
        surface.setBackgroundResource(R.color.card);
        surface.addView(root, new LinearLayout.LayoutParams(-1, 0, 1));
        boolean toolbar = root.findViewById(R.id.toolbar) != null;
        boolean bottomBar = root.findViewById(R.id.navigation) != null
                || root.findViewById(R.id.bottomActions) != null;
        ViewCompat.setOnApplyWindowInsetsListener(surface, (view, insets) -> {
            var bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            boolean alert = banner.getVisibility() == View.VISIBLE;
            int top = topInset(alert ? 0 : bars.top);
            boolean keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
            int bottom = bottomInset(bars.bottom, keyboard);
            view.setPadding(0, alert ? bars.top : toolbar ? top : 0, 0, bottomBar ? bottom : 0);
            var params = (LinearLayout.LayoutParams) banner.getLayoutParams();
            params.setMargins(bars.left, 0, bars.right, 0);
            root.setPadding(bars.left, toolbar ? 0 : top, bars.right, bottomBar ? 0 : bottom);
            onKeyboard(keyboard);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(surface);
        boolean light = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
        var controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(light);
        controller.setAppearanceLightNavigationBars(light);
    }
}
