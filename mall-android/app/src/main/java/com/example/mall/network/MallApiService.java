package com.example.mall.network;

import com.example.mall.model.CartChange;
import com.example.mall.model.CartLine;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.model.Credentials;
import com.example.mall.model.LoginResponse;
import com.example.mall.model.Order;
import com.example.mall.model.Product;
import com.example.mall.model.Result;
import java.util.List;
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
    Call<Result<LoginResponse>> login(@Body Credentials input);

    @POST("api/auth/logout")
    Call<Result<Void>> logout(@Header("Authorization") String authorization);

    @GET("api/cart")
    Call<Result<List<CartLine>>> cart();

    @POST("api/cart/add")
    Call<Result<CartLine>> add(@Body CartChange input);

    @PUT("api/cart/{id}")
    Call<Result<CartLine>> update(@Path("id") long id, @Body CartChange input);

    @DELETE("api/cart/{id}")
    Call<Result<Void>> remove(@Path("id") long id);

    @POST("api/orders/create")
    Call<Result<Order>> checkout(@Body CheckoutRequest input);

    @GET("api/orders")
    Call<Result<List<Order>>> orders();

    @GET("api/orders/{id}")
    Call<Result<Order>> order(@Path("id") long id);
}
