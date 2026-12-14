package com.example.mall.ui.catalog;

import android.content.*;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import com.example.mall.R;
import com.example.mall.databinding.ActivityProductDetailBinding;
import com.example.mall.db.ProductCache;
import com.example.mall.model.Product;
import com.example.mall.model.Result;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.checkout.CheckoutActivity;
import com.example.mall.ui.shared.ProductActions;
import retrofit2.Call;

public class ProductDetailActivity extends ShoppingScreen {
    private ActivityProductDetailBinding ui;
    private long id;
    private Call<Result<Product>> request;

    public static void open(Context context, long id) {
        context.startActivity(new Intent(context, ProductDetailActivity.class).putExtra("productId", id));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityProductDetailBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        id = getIntent().getLongExtra("productId", 0);
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> load());
        ui.add.setOnClickListener(v -> ProductActions.add(v, id));
        ui.buy.setOnClickListener(v -> startActivity(new Intent(this, CheckoutActivity.class).putExtra("productId", id)));
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (request != null) request.cancel();
        ui.body.setVisibility(View.GONE);
        ui.retry.setVisibility(View.GONE);
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setText(R.string.loading);
        ui.add.setTag(null);
        actions(false);
        request = RetrofitClient.API.detail(id);
        var active = request;
        active.enqueue(new ApiCallback<>() {
            @Override public void success(Product data) { showProduct(data, true); }
            @Override public void failure(String message) {
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
            @Override public void disconnected() {
                ProductCache.get(ProductDetailActivity.this).read(id, rows -> {
                    if (active != request || active.isCanceled()) return;
                    if (rows.isEmpty()) failure(getString(R.string.failed));
                    else showProduct(rows.get(0), false);
                });
            }
        });
    }

    private void actions(boolean enabled) {
        ui.add.setEnabled(enabled);
        ui.buy.setEnabled(enabled);
        ui.buy.setAlpha(enabled ? 1f : .45f);
    }

    private void showProduct(Product p, boolean online) {
        ui.body.setVisibility(View.VISIBLE);
        ui.status.setVisibility(online ? View.GONE : View.VISIBLE);
        ui.status.setText("离线缓存 · 联网后可购买");
        ui.retry.setVisibility(online ? View.GONE : View.VISIBLE);
        ProductActions.cover(ui.icon, p.cover);
        ui.name.setText(p.name);
        ui.price.setText(getString(R.string.price, p.price));
        ui.original.setVisibility(p.originalPrice.compareTo(p.price) > 0 ? View.VISIBLE : View.GONE);
        ui.original.setText(getString(R.string.original, p.originalPrice));
        ui.original.setPaintFlags(ui.original.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        ui.info.setText(getString(R.string.info, p.category, p.sales) + " · 库存 " + p.stock);
        ui.description.setText(p.description);
        ui.buy.setText(p.stock == 0 ? R.string.sold_out : R.string.buy);
        actions(online && p.stock > 0);
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
