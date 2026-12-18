package com.example.mall.network;

import com.example.mall.utils.SessionManager;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitClient {
    public static MallApiService API;
    public static SessionManager session;

    public static void init(SessionManager manager) {
        session = manager;
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            String url = request.url().toString();
            if (!url.startsWith(ApiConfig.BASE_URL + "api/member/")
                    && !url.startsWith(ApiConfig.BASE_URL + "api/cart")
                    && !url.startsWith(ApiConfig.BASE_URL + "api/orders")) {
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
