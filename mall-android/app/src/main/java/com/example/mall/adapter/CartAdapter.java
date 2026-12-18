package com.example.mall.adapter;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.ItemCartBinding;
import com.example.mall.model.CartLine;
import com.example.mall.ui.shared.ProductActions;
import com.example.mall.ui.shared.PriceFormatter;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.Holder> {
    public interface Actions {
        void edit(CartLine line, Integer quantity, Boolean checked);
        void remove(CartLine line);
    }

    private final List<CartLine> lines;
    private final Actions actions;
    private boolean busy;

    public CartAdapter(List<CartLine> lines, Actions actions) {
        this.lines = lines;
        this.actions = actions;
    }

    public void setBusy(boolean value) {
        busy = value;
        notifyDataSetChanged();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemCartBinding row;
        Holder(ItemCartBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
        return new Holder(ItemCartBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(Holder holder, int position) {
        var row = holder.row;
        CartLine l = lines.get(position);
        row.name.setText(l.name);
        PriceFormatter.setPrice(row.price, l.price);
        row.stock.setTextColor(holder.itemView.getContext().getColor(l.available() ? R.color.secondary : R.color.error));
        row.stock.setText(!l.published ? "已下架" : l.available() ? "库存 " + l.stock : "库存不足 · 剩余 " + l.stock);
        row.quantity.setText(String.valueOf(l.quantity));
        ProductActions.cover(row.icon, l.cover);
        row.checked.setContentDescription(l.name);
        row.checked.setEnabled(!busy && l.available());
        row.checked.setChecked(l.available() && l.checked);
        row.checked.setOnClickListener(v -> actions.edit(l, null, row.checked.isChecked()));
        row.minus.setEnabled(!busy && l.published && l.stock > 0 && l.quantity > 1);
        row.minus.setOnClickListener(v -> actions.edit(l, Math.min(l.quantity - 1, l.stock), null));
        row.plus.setEnabled(!busy && l.published && l.quantity < l.stock);
        row.plus.setOnClickListener(v -> actions.edit(l, l.quantity + 1, null));
        row.remove.setEnabled(!busy);
        row.remove.setOnClickListener(v -> actions.remove(l));
    }

    @Override public int getItemCount() { return lines.size(); }
}
