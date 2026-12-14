package com.example.mall.ui;

import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.mall.R;
import com.example.mall.adapter.ProductAdapter;
import com.example.mall.databinding.ActivityMainBinding;
import com.example.mall.model.*;
import com.example.mall.network.RetrofitClient;
import java.util.List;
import retrofit2.*;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private Call<Result<List<Product>>> request;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            var bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(binding.getRoot());
        binding.products.setLayoutManager(new GridLayoutManager(this, 2));
        binding.retry.setOnClickListener(v -> load());
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void showStatus(int message) {
        binding.status.setText(message);
        binding.status.setVisibility(View.VISIBLE);
        binding.retry.setVisibility(message == R.string.loading ? View.GONE : View.VISIBLE);
    }

    private void load() {
        if (request != null) request.cancel();
        binding.products.setAdapter(null);
        showStatus(R.string.loading);
        request = RetrofitClient.API.products(null, null);
        request.enqueue(new Callback<>() {
            @Override public void onResponse(Call<Result<List<Product>>> call, Response<Result<List<Product>>> response) {
                if (call.isCanceled()) return;
                Result<List<Product>> result = response.body();
                if (result == null || result.code != 200 || result.data == null) {
                    showStatus(R.string.failed);
                } else if (result.data.isEmpty()) {
                    showStatus(R.string.empty);
                } else {
                    binding.status.setVisibility(View.GONE);
                    binding.products.setAdapter(new ProductAdapter(result.data));
                }
            }

            @Override public void onFailure(Call<Result<List<Product>>> call, Throwable error) {
                if (!call.isCanceled()) showStatus(R.string.failed);
            }
        });
    }

    @Override protected void onDestroy() {
        request.cancel();
        super.onDestroy();
    }
}
