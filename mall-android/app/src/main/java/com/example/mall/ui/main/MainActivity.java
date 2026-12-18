package com.example.mall.ui.main;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import androidx.lifecycle.MutableLiveData;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import com.example.mall.R;
import com.example.mall.databinding.ActivityMainBinding;
import com.example.mall.model.CartLine;
import com.example.mall.network.ApiCallback;
import com.example.mall.ui.auth.LoginActivity;
import com.example.mall.ui.base.Screen;
import com.example.mall.ui.cart.CartFragment;
import com.example.mall.ui.catalog.CategoryFragment;
import com.example.mall.ui.catalog.HomeFragment;
import com.example.mall.ui.profile.ProfileFragment;
import java.util.List;
import retrofit2.Call;
import static com.example.mall.network.RetrofitClient.*;

public class MainActivity extends Screen implements SharedPreferences.OnSharedPreferenceChangeListener {
    private ActivityMainBinding binding;
    private int navigationGap;
    private final MutableLiveData<Integer> navigationSpace = new MutableLiveData<>(0);
    private boolean leaving;
    private Call<?> validation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        navigationGap = ((ViewGroup.MarginLayoutParams) binding.navigation.getLayoutParams()).bottomMargin;
        binding.navigation.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateNavigationSpace());
        content(binding.getRoot());
        requireSecondBack();
        binding.navigation.setOnItemSelectedListener(item -> {
            resetExit();
            int id = item.getItemId();
            if (getSupportFragmentManager().isStateSaved()) return false;
            Fragment page = id == R.id.category ? new CategoryFragment()
                    : id == R.id.cart ? new CartFragment()
                    : id == R.id.profile ? new ProfileFragment() : new HomeFragment();
            getSupportFragmentManager().beginTransaction().setReorderingAllowed(true)
                    .setCustomAnimations(R.anim.enter, R.anim.leave)
                    .replace(R.id.container, page).commit();
            binding.toolbar.setTitle(item.getTitle());
            return true;
        });
        if (state == null) selectPage(getIntent());
        binding.navigation.setOnItemReselectedListener(item -> {});
        if (!session.token().isEmpty()) {
            var check = API.cart();
            validation = check;
            check.enqueue(new ApiCallback<>() {
                @Override public void success(List<CartLine> data) {}
                @Override public void failure(String message) {
                    // 401 由拦截器处理，网络暂不可用时保留会话。
                }
            });
        }
    }

    @Override protected void onRestoreInstanceState(Bundle state) {
        super.onRestoreInstanceState(state);
        binding.toolbar.setTitle(binding.navigation.getMenu().findItem(binding.navigation.getSelectedItemId()).getTitle());
    }

    @Override protected int bottomInset(int bottom, boolean keyboard) {
        if (keyboard) return bottom;
        // Let content draw behind the gesture handle. Only the floating bar needs clearance.
        var margins = (ViewGroup.MarginLayoutParams) binding.navigation.getLayoutParams();
        if (margins.bottomMargin != navigationGap + bottom) {
            margins.bottomMargin = navigationGap + bottom;
            binding.navigation.setLayoutParams(margins);
        }
        return 0;
    }

    @Override protected void onKeyboard(boolean visible) {
        binding.navigation.setVisibility(visible ? View.GONE : View.VISIBLE);
        updateNavigationSpace();
    }

    private void updateNavigationSpace() {
        View nav = binding.navigation;
        var margins = (ViewGroup.MarginLayoutParams) nav.getLayoutParams();
        int space = nav.getVisibility() == View.VISIBLE
                ? nav.getHeight() + margins.topMargin + margins.bottomMargin : 0;
        if (navigationSpace.getValue() != space) navigationSpace.setValue(space);
    }

    // Keep the list's own end caption and add clearance only at the end of scrolling.
    public void reserveNavigationSpace(Fragment page, View target) {
        int bottom = target.getPaddingBottom();
        navigationSpace.observe(page.getViewLifecycleOwner(), space ->
                target.setPadding(target.getPaddingLeft(), target.getPaddingTop(),
                        target.getPaddingRight(), bottom + space));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        selectPage(intent);
    }

    private void selectPage(Intent intent) {
        binding.navigation.setSelectedItemId(intent.getBooleanExtra("cart", false) ? R.id.cart : R.id.home);
    }

    public void showHome() { binding.navigation.setSelectedItemId(R.id.home); }

    @Override protected void onStart() {
        super.onStart();
        session.listen(this);
        if (session.token().isEmpty()) leave(true);
    }

    @Override protected void onStop() {
        session.removeListener(this);
        super.onStop();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (session.token().isEmpty()) leave(true);
    }

    public void logout() {
        String token = session.token();
        leave(false);
        session.clearIfCurrent(token);
        API.logout("Bearer " + token).enqueue(new ApiCallback.Empty() {
            @Override public void success(Void ignored) {}
            @Override public void failure(String message) {
                // 离线时仍然完成本地退出。
            }
        });
    }

    private void leave(boolean expired) {
        if (leaving) return;
        leaving = true;
        if (expired) Toast.makeText(this, "登录已过期，请重新登录", Toast.LENGTH_SHORT).show();
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    @Override protected void onDestroy() {
        if (validation != null) validation.cancel();
        super.onDestroy();
    }
}
