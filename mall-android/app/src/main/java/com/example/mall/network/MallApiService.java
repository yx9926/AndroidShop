package com.example.mall.network;

import com.example.mall.model.CarouselConfig;
import com.example.mall.model.CartChange;
import com.example.mall.model.Coupon;
import com.example.mall.model.Notice;
import com.example.mall.model.Review;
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
    @GET("api/member/coupons")
    Call<Result<List<Coupon>>> coupons();

    @POST("api/member/coupons/{id}")
    Call<Result<List<Coupon>>> claim(@Path("id") long id);

    @GET("api/member/messages")
    Call<Result<List<Notice>>> messages();

    @POST("api/member/messages/read")
    Call<Result<Void>> readMessages();

    @FormUrlEncoded @POST("api/orders/{id}/refund")
    Call<Result<Order>> refund(@Path("id") long id, @Field("reason") String reason);

    @FormUrlEncoded @POST("api/orders/{id}/reviews")
    Call<Result<Review>> review(@Path("id") long id, @Field("productId") long productId,
            @Field("rating") int rating, @Field("content") String content);

    @GET("api/products/{id}/reviews")
    Call<Result<List<Review>>> reviews(@Path("id") long id);

    @GET("api/home/carousel")
    Call<Result<CarouselConfig>> carousel();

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

    @POST("api/orders/{id}/pay")
    Call<Result<Order>> pay(@Path("id") long id);

    @POST("api/orders/{id}/cancel")
    Call<Result<Order>> cancel(@Path("id") long id);

    @POST("api/orders/{id}/receive")
    Call<Result<Order>> receive(@Path("id") long id);

    @POST("api/orders/{id}/complete")
    Call<Result<Order>> complete(@Path("id") long id);

    @GET("api/orders/{id}")
    Call<Result<Order>> order(@Path("id") long id);
}
