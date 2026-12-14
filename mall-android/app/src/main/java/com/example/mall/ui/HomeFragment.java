package com.example.mall.ui;

import com.example.mall.adapter.ProductAdapter;
import com.example.mall.model.*;
import com.example.mall.network.RetrofitClient;
import java.util.List;
import retrofit2.Call;

public class HomeFragment extends ListPage<Product> {
    @Override Call<Result<List<Product>>> fetch() { return RetrofitClient.API.products(null, null); }

    @Override void display(List<Product> products) {
        binding.products.setAdapter(new ProductAdapter(products));
    }
}
