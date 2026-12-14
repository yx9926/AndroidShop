package com.example.mall.ui.order;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import androidx.recyclerview.widget.*;
import com.example.mall.R;
import com.example.mall.adapter.OrderAdapter;
import com.example.mall.databinding.*;
import com.example.mall.model.Order;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import java.util.List;
import retrofit2.Call;

public class OrderListActivity extends ShoppingScreen {
    private ActivityOrdersBinding ui;
    private Call<?> request;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityOrdersBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.orders.setLayoutManager(new LinearLayoutManager(this));
        ui.retry.setOnClickListener(v -> load());
        load();
    }

    private void load() {
        ui.status.setText("正在加载订单…");
        ui.retry.setVisibility(View.GONE);
        var call = RetrofitClient.API.orders();
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Order> data) {
                ui.status.setCompoundDrawablesWithIntrinsicBounds(0, R.drawable.ic_package, 0, 0);
                ui.status.setText("还没有订单");
                ui.status.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                ui.orders.setAdapter(new OrderAdapter(data, id -> startActivity(new Intent(OrderListActivity.this,
                        OrderDetailActivity.class).putExtra("orderId", id))));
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
