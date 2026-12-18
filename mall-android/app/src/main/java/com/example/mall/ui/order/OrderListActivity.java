package com.example.mall.ui.order;

import android.content.Intent;
import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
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
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (request != null) request.cancel();
        ui.orders.setAdapter(null);
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setCompoundDrawables(null, null, null, null);
        Feedback.status(ui.status, "正在加载订单…", false);
        ui.retry.setVisibility(View.GONE);
        var call = RetrofitClient.API.orders();
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Order> data) {
                ui.status.setCompoundDrawablesWithIntrinsicBounds(0, R.drawable.ic_package, 0, 0);
                String filter = getIntent().getStringExtra("status");
                if (filter != null) {
                    if (data.stream().allMatch(o -> java.util.Arrays.asList("待付款", "待发货", "待收货", "待完成", "已完成", "已取消", "退款审核中", "已退款").contains(o.status))) {
                        data = data.stream().filter(o -> filter.equals(o.status)).collect(java.util.stream.Collectors.toList());
                        ui.toolbar.setTitle(filter);
                    } else {
                        android.widget.Toast.makeText(OrderListActivity.this, "暂无订单状态，显示全部订单", android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
                ui.status.setText(R.string.empty);
                ui.status.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
                ui.orders.setAdapter(new OrderAdapter(data, id -> startActivity(new Intent(OrderListActivity.this,
                        OrderDetailActivity.class).putExtra("orderId", id))));
            }
            @Override public void failure(String message) {
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
