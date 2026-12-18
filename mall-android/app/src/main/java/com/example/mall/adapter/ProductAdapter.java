package com.example.mall.adapter;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.*;
import com.example.mall.model.Product;
import com.example.mall.ui.catalog.ProductDetailActivity;
import com.example.mall.ui.shared.ProductActions;
import com.example.mall.ui.shared.PriceFormatter;
import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final List<Product> items;
    private List<Product> feature;
    private final boolean online;
    private Runnable added = () -> {};

    public ProductAdapter onAdded(Runnable callback) {
        added = callback;
        return this;
    }

    public ProductAdapter(List<Product> items, List<Product> feature, boolean online) {
        this.items = items;
        this.feature = feature == null ? java.util.Collections.emptyList() : feature;
        this.online = online;
    }

    private int page;
    private java.util.function.Consumer<List<Product>> onShown;

    public void onFeatureShown(java.util.function.Consumer<List<Product>> listener) {
        onShown = listener;
    }

    public int featurePage() { return page; }
    public long currentProduct() { return page < feature.size() ? feature.get(page).id : 0; }

    public void restorePage(int index, long id) {
        if (index >= 0 && index < feature.size() && feature.get(index).id == id) page = index;
    }

    public List<Product> retainedFeature(List<Product> catalog) {
        List<Product> retained = new java.util.ArrayList<>();
        for (Product old : feature) {
            for (Product current : catalog) {
                if (current.id == old.id && current.stock > 0) {
                    retained.add(current);
                    break;
                }
            }
        }
        return retained;
    }

    public void restoreFeature(ProductAdapter previous) {
        int index = previous.page;
        if (index < previous.feature.size() && index < feature.size()
                && previous.feature.get(index).id == feature.get(index).id) page = index;
    }

    public void updateFeature(List<Product> picks) {
        if (feature.equals(picks)) return;
        boolean hadFeature = !feature.isEmpty();
        page = page < feature.size() && page < picks.size()
                && feature.get(page).id == picks.get(page).id ? page : 0;
        feature = picks;
        if (!hadFeature) notifyItemInserted(0);
        else if (picks.isEmpty()) notifyItemRemoved(0);
        else notifyItemChanged(0, "carousel");
    }

    @Override public int getItemViewType(int position) {
        return !feature.isEmpty() && position == 0 ? 1 : 0;
    }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
        var inflater = LayoutInflater.from(parent.getContext());
        if (type == 1) return new FeatureCarousel(ItemCarouselBinding.inflate(inflater, parent, false));
        View view = inflater.inflate(R.layout.item_product, parent, false);
        return new RecyclerView.ViewHolder(view) {};
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof FeatureCarousel carousel) {
            var bound = feature;
            carousel.bind(bound, page, index -> page = index, () -> {
                if (bound == feature && onShown != null) onShown.accept(bound);
            });
            return;
        }
        Product p = items.get(feature.isEmpty() ? position : position - 1);
        bindCard(ItemProductBinding.bind(holder.itemView), p, online, added);
    }

    public static void bindCard(ItemProductBinding row, Product p, boolean online, Runnable added) {
        var context = row.getRoot().getContext();
        row.getRoot().setOnClickListener(v -> ProductDetailActivity.open(context, p.id));
        row.name.setText(p.name);
        PriceFormatter.setPrice(row.price, p.price);
        row.info.setText(p.stock > 0 ? context.getString(R.string.sold_format, p.sales)
                : context.getString(R.string.sold_out));
        row.promo.setText(p.originalPrice != null && p.originalPrice.compareTo(p.price) > 0
                ? R.string.discount : R.string.recommend);
        row.promo.setVisibility(View.VISIBLE);
        ProductActions.cover(row.icon, p.cover);
        row.add.setVisibility(View.VISIBLE);
        row.add.setTag(null);
        row.add.setEnabled(online && p.stock > 0);
        row.add.setAlpha(row.add.isEnabled() ? 1f : .35f);
        row.add.setOnClickListener(v -> ProductActions.add(v, p.id, 1, added));
    }

    @Override public int getItemCount() {
        return items.size() + (feature.isEmpty() ? 0 : 1);
    }
}
