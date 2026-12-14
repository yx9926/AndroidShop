package com.example.mall;

import android.app.Application;
import com.example.mall.network.RetrofitClient;
import com.example.mall.utils.SessionManager;

public class MallApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        RetrofitClient.init(new SessionManager(this));
    }
}
