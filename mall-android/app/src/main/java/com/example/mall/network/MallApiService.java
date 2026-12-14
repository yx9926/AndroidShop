package com.example.mall.network;

import com.example.mall.model.*;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.*;

public interface MallApiService {
    @GET("api/products")
    Call<Result<List<Product>>> products(@Query("category") String category, @Query("keyword") String keyword);

    @GET("api/products/{id}")
    Call<Result<Product>> detail(@Path("id") long id);
}
