package com.example.mall.adapter;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.*;
import com.example.mall.model.Product;
import com.example.mall.ui.catalog.ProductDetailActivity;
import com.example.mall.ui.shared.ProductActions;
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final List<Product> items;
    private final Product feature;
    private final boolean online;

    public ProductAdapter(List<Product> items, Product feature, boolean online) {
        this.items = items;
        this.feature = feature;
        this.online = online;
    }

    @Override public int getItemViewType(int position) {
        return feature != null && position == 0 ? 1 : 0;
    }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
        var inflater = LayoutInflater.from(parent.getContext());
        View view = inflater.inflate(type == 1 ? R.layout.item_feature : R.layout.item_product, parent, false);
        return new RecyclerView.ViewHolder(view) {};
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        View view = holder.itemView;
        var context = view.getContext();
        boolean banner = getItemViewType(position) == 1;
        Product p = banner ? feature : items.get(feature == null ? position : position - 1);
        view.setOnClickListener(v -> ProductDetailActivity.open(context, p.id));
        if (banner) {
            var row = ItemFeatureBinding.bind(view);
            row.badge.setText(p.originalPrice.compareTo(p.price) > 0 ? R.string.discount : R.string.recommend);
            row.name.setText(p.name);
            row.price.setText(context.getString(R.string.price, p.price));
            ProductActions.cover(row.icon, p.cover);
            return;
        }
        var row = ItemProductBinding.bind(view);
        row.name.setText(p.name);
        row.price.setText(context.getString(R.string.price, p.price));
        row.info.setText(p.stock > 0 ? context.getString(R.string.info, p.category, p.sales)
                : context.getString(R.string.sold_out));
        ProductActions.cover(row.icon, p.cover);
        row.add.setVisibility(View.VISIBLE);
        row.add.setTag(null);
        row.add.setEnabled(online && p.stock > 0);
        row.add.setAlpha(row.add.isEnabled() ? 1f : .35f);
        row.add.setOnClickListener(v -> ProductActions.add(v, p.id));
    }

    @Override public int getItemCount() {
        return items.size() + (feature == null ? 0 : 1);
    }
}
