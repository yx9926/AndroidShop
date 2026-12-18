package com.example.mall.utils;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.mall.model.LoginResponse;

public final class SessionManager {
    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this(context, com.example.mall.network.ApiConfig.BASE_URL);
    }

    SessionManager(Context context, String endpoint) {
        String scope = okio.ByteString.encodeUtf8(endpoint).sha256().hex();
        prefs = context.getSharedPreferences("session-" + scope, Context.MODE_PRIVATE);
    }

    public String token() { return prefs.getString("token", ""); }
    public String username() { return prefs.getString("username", ""); }
    public long userId() { return prefs.getLong("userId", 0); }

    public synchronized void save(LoginResponse login) {
        prefs.edit().putString("token", login.token).putLong("userId", login.userId)
                .putString("username", login.username).apply();
    }

    // 旧请求的 401 不应清除后来登录的账号。
    public synchronized void clearIfCurrent(String expected) {
        if (expected.equals(token())) prefs.edit().remove("token").remove("username").remove("userId").apply();
    }

    public void listen(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    public void removeListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }
}
