package com.example.mall.adapter;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.ItemProductBinding;
import com.example.mall.model.Product;
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.Holder> {
    private final List<Product> items;

    public ProductAdapter(List<Product> items) {
        this.items = items;
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemProductBinding row;

        Holder(ItemProductBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
        return new Holder(ItemProductBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(Holder holder, int position) {
        Product p = items.get(position);
        ItemProductBinding row = holder.row;
        var context = row.getRoot().getContext();
        row.name.setText(p.name);
        row.price.setText(context.getString(R.string.price, p.price));
        row.info.setText(context.getString(R.string.info, p.category, p.sales));
        row.icon.setText(switch (p.cover) {
            case "headphones" -> "🎧";
            case "battery" -> "🔋";
            case "mouse" -> "🖱️";
            case "keyboard" -> "⌨️";
            case "shirt" -> "👕";
            case "jacket" -> "🧥";
            case "shoe" -> "👟";
            case "bag" -> "👜";
            case "nuts" -> "🥜";
            case "chocolate" -> "🍫";
            case "biscuit" -> "🍪";
            case "mango" -> "🥭";
            case "cup" -> "☕";
            case "tissue" -> "🧻";
            case "towel" -> "🧺";
            case "umbrella" -> "☂️";
            default -> "📦";
        });
    }

    @Override public int getItemCount() {
        return items.size();
    }
}
