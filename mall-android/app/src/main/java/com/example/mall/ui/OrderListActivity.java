package com.example.mall.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import androidx.recyclerview.widget.*;
import com.example.mall.R;
import com.example.mall.databinding.*;
import com.example.mall.model.ShopModels.Order;
import com.example.mall.network.*;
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
                ui.orders.setAdapter(new OrderAdapter(data));
            }
            @Override public void failure(String message) {
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    private static class Holder extends RecyclerView.ViewHolder {
        final ItemOrderBinding row;
        Holder(ItemOrderBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    private class OrderAdapter extends RecyclerView.Adapter<Holder> {
        private final List<Order> orders;
        OrderAdapter(List<Order> orders) { this.orders = orders; }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            return new Holder(ItemOrderBinding.inflate(getLayoutInflater(), parent, false));
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            Order order = orders.get(position);
            holder.row.time.setText(Receipt.time(order.createdAt));
            holder.row.number.setText(getString(R.string.order_no, order.orderNo));
            holder.row.total.setText(getString(R.string.total, order.total));
            holder.itemView.setOnClickListener(v -> startActivity(new Intent(OrderListActivity.this,
                    OrderDetailActivity.class).putExtra("orderId", order.id)));
        }

        @Override public int getItemCount() { return orders.size(); }
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
