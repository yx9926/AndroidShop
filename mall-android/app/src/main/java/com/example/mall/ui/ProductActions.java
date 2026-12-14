package com.example.mall.ui;

import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;
import com.bumptech.glide.Glide;
import com.example.mall.R;
import com.example.mall.model.ShopModels.*;
import com.example.mall.network.*;

public final class ProductActions {
    public static void cover(ImageView icon, String path) {
        String url = path != null && path.startsWith("/api/covers/") ? ApiConfig.BASE_URL + path.substring(1) : null;
        Glide.with(icon).load(url).placeholder(R.drawable.ic_package).error(R.drawable.ic_package).into(icon);
    }

    public static void add(View button, long id) {
        button.setEnabled(false);
        button.setTag(id);
        CartChange input = new CartChange();
        input.productId = id;
        input.quantity = 1;
        RetrofitClient.API.add(input).enqueue(new ApiCallback<>() {
            private void finish(String text) {
                if (Long.valueOf(id).equals(button.getTag())) button.setEnabled(true);
                if (button.isAttachedToWindow()) Toast.makeText(button.getContext(), text, Toast.LENGTH_SHORT).show();
            }
            @Override public void success(Line line) { finish("已加入购物车"); }
            @Override public void failure(String message) { finish(message); }
        });
    }
}
