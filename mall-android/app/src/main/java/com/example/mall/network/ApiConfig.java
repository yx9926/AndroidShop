package com.example.mall.network;

import com.example.mall.BuildConfig;

public final class ApiConfig {
    // 真机用 -PusbBackend=true 构建，并执行 adb reverse tcp:8080 tcp:8080。
    public static final String BASE_URL = !BuildConfig.SERVER_URL.isEmpty()
            ? BuildConfig.SERVER_URL : BuildConfig.USB_BACKEND
            ? "http://127.0.0.1:8080/" : "http://10.0.2.2:8080/";
}
