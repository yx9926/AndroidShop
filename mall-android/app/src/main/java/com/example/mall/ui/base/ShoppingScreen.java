package com.example.mall.ui.base;

import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;
import com.example.mall.ui.auth.LoginActivity;
import static com.example.mall.network.RetrofitClient.session;

public abstract class ShoppingScreen extends Screen implements SharedPreferences.OnSharedPreferenceChangeListener {
    @Override protected void onStart() {
        super.onStart();
        session.listen(this);
        checkSession();
    }

    @Override protected void onStop() {
        session.removeListener(this);
        super.onStop();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        checkSession();
    }

    private void checkSession() {
        if (!isFinishing() && session.token().isEmpty()) {
            Toast.makeText(this, "登录已过期，请重新登录", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        }
    }
}
