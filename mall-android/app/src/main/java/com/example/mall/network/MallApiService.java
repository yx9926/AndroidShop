package com.example.mall.network;

import com.example.mall.model.*;
import java.util.List;
import com.example.mall.model.ShopModels.*;
import retrofit2.Call;
import retrofit2.http.*;

public interface MallApiService {
    @GET("api/products")
    Call<Result<List<Product>>> products(@Query("category") String category, @Query("keyword") String keyword);

    @GET("api/products/{id}")
    Call<Result<Product>> detail(@Path("id") long id);

    @POST("api/auth/register")
    Call<Result<Long>> register(@Body Credentials input);

    @POST("api/auth/login")
    Call<Result<Login>> login(@Body Credentials input);

    @POST("api/auth/logout")
    Call<Result<Void>> logout(@Header("Authorization") String authorization);

    @GET("api/cart")
    Call<Result<List<Line>>> cart();

    @POST("api/cart/add")
    Call<Result<Line>> add(@Body CartChange input);

    @PUT("api/cart/{id}")
    Call<Result<Line>> update(@Path("id") long id, @Body CartChange input);

    @DELETE("api/cart/{id}")
    Call<Result<Void>> remove(@Path("id") long id);

    @POST("api/orders/create")
    Call<Result<Order>> checkout(@Body Submit input);

    @GET("api/orders")
    Call<Result<List<Order>>> orders();

    @GET("api/orders/{id}")
    Call<Result<Order>> order(@Path("id") long id);
}
