package com.example.mall.ui;

import android.os.Bundle;
import android.view.View;
import com.example.mall.R;
import com.example.mall.databinding.ActivityOrderDetailBinding;
import com.example.mall.model.ShopModels.*;
import com.example.mall.network.*;
import retrofit2.Call;

public class OrderDetailActivity extends ShoppingScreen {
    private ActivityOrderDetailBinding ui;
    private Call<?> request;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityOrderDetailBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> load());
        load();
    }

    private void load() {
        ui.status.setText("正在加载订单…");
        ui.retry.setVisibility(View.GONE);
        var call = RetrofitClient.API.order(getIntent().getLongExtra("orderId", 0));
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Order order) {
                ui.body.setVisibility(View.VISIBLE);
                ui.status.setVisibility(View.GONE);
                ui.number.setText(getString(R.string.order_no, order.orderNo));
                ui.time.setText(Receipt.time(order.createdAt));
                ui.receiver.setText(order.receiver + "　" + order.phone);
                ui.address.setText(order.address);
                for (OrderItem line : order.items) {
                    Receipt.add(ui.items, line.name, line.cover, line.price, line.quantity);
                }
                ui.total.setText(getString(R.string.total, order.total));
            }
            @Override public void failure(String message) {
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
