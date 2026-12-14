package com.example.mall.network;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import com.example.mall.utils.SessionManager;
import okhttp3.OkHttpClient;

public final class RetrofitClient {
    public static MallApiService API;
    public static SessionManager session;

    public static void init(SessionManager manager) {
        session = manager;
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            String path = request.url().encodedPath();
            if (!path.startsWith("/api/cart") && !path.startsWith("/api/orders")) {
                return chain.proceed(request);
            }
            String token = manager.token();
            var response = chain.proceed(request.newBuilder()
                    .header("Authorization", "Bearer " + token).build());
            if (response.code() == 401) manager.clearIfCurrent(token);
            return response;
        }).build();
        API = new Retrofit.Builder().baseUrl(ApiConfig.BASE_URL).client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(MallApiService.class);
    }
}
