package com.example.mall.adapter;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.ItemOrderBinding;
import com.example.mall.model.Order;
import com.example.mall.ui.shared.Receipt;
import com.example.mall.ui.shared.PriceFormatter;
import java.util.List;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
    private final List<Order> orders;
    private final java.util.function.LongConsumer open;

    public OrderAdapter(List<Order> orders, java.util.function.LongConsumer open) {
        this.orders = orders;
        this.open = open;
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemOrderBinding row;
        Holder(ItemOrderBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
        return new Holder(ItemOrderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(Holder holder, int position) {
        Order order = orders.get(position);
        holder.row.orderState.setText(order.status == null ? "历史订单" : order.status);
        holder.row.openOrder.setText(switch (order.status == null ? "" : order.status) {
            case "待付款" -> "去付款 ›";
            case "待发货" -> "查看发货 ›";
            case "待收货" -> "去收货 ›";
            case "待完成" -> "去完成 ›";
            case "已完成" -> "查看 / 评价 ›";
            default -> "查看详情 ›";
        });
        holder.row.time.setText(Receipt.time(order.createdAt));
        holder.row.number.setText(holder.itemView.getContext().getString(R.string.order_no, order.orderNo));
        PriceFormatter.setTotal(holder.row.total, order.total);
        holder.itemView.setOnClickListener(v -> open.accept(order.id));
    }

    @Override public int getItemCount() { return orders.size(); }
}
