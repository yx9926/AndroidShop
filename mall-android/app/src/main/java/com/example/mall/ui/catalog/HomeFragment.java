package com.example.mall.ui.catalog;

import com.example.mall.ui.main.MainActivity;

import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.*;
import com.example.mall.ui.shared.Interests;
import android.widget.TextView;
import androidx.core.view.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.mall.R;
import com.example.mall.adapter.ProductAdapter;
import com.example.mall.databinding.FragmentCatalogBinding;
import com.example.mall.db.ProductCache;
import com.example.mall.model.CarouselConfig;
import com.example.mall.model.Product;
import com.example.mall.model.Result;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.google.android.material.chip.Chip;
import java.util.*;
import java.util.stream.Collectors;
import retrofit2.Call;

public class HomeFragment extends Fragment {
    private FragmentCatalogBinding ui;
    private Call<Result<List<Product>>> request;
    private Call<Result<CarouselConfig>> carouselRequest;
    private CarouselConfig carousel;
    private boolean carouselReady;
    private List<Product> automatic;
    private boolean catalogReady;
    private int restoredPage;
    private long restoredId;
    private boolean recorded;
    private List<Product> catalog = Collections.emptyList();
    private String selected;
    private boolean offline;
    private String lastFilter;
    private android.os.Parcelable scroll;

    public HomeFragment() { super(R.layout.fragment_catalog); }
    boolean split() { return false; }

    @Override public void onViewCreated(View view, Bundle state) {
        ui = FragmentCatalogBinding.bind(view);
        MainActivity host = (MainActivity) requireActivity();
        host.reserveNavigationSpace(this, ui.products);
        host.reserveNavigationSpace(this, ui.categories);
        if (state != null) {
            scroll = androidx.core.os.BundleCompat.getParcelable(state, "grid", android.os.Parcelable.class);
            selected = state.getString("category");
            restoredPage = state.getInt("carouselPage");
            restoredId = state.getLong("carouselId");
        }
        if (split()) {
            int gap = getResources().getDimensionPixelSize(R.dimen.gap);
            ui.searchHeader.setBackgroundResource(R.color.card);
            ui.searchHeader.setPadding(gap, 0, gap, gap);
        }
        ui.contentPanel.setBackgroundResource(split() ? R.color.card : R.color.page);
        ui.filters.setVisibility(split() ? View.GONE : View.VISIBLE);
        ui.rail.setVisibility(split() ? View.VISIBLE : View.GONE);
        ui.refresh.setColorSchemeResources(R.color.brand);
        ui.refresh.setOnRefreshListener(() -> load());
        ui.retry.setOnClickListener(v -> load());
        View.OnClickListener open = v -> startActivity(new android.content.Intent(requireContext(), SearchActivity.class));
        ui.searchBar.keyword.setFocusable(false);
        ui.searchBar.keyword.setOnClickListener(open);
        ui.searchBar.search.setOnClickListener(open);
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (ui != null && ui.products.getLayoutManager() != null) {
            out.putParcelable("grid", ui.products.getLayoutManager().onSaveInstanceState());
        }
        if (ui != null && ui.products.getAdapter() instanceof ProductAdapter adapter && adapter.currentProduct() != 0) {
            restoredPage = adapter.featurePage();
            restoredId = adapter.currentProduct();
        }
        out.putInt("carouselPage", restoredPage);
        out.putLong("carouselId", restoredId);
        out.putString("category", selected);
    }

    @Override public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (request != null) request.cancel();
        if (carouselRequest != null) carouselRequest.cancel();
        catalogReady = false;
        recorded = false;
        carouselReady = false;
        ui.status.setVisibility(View.VISIBLE);
        ui.emptyPanel.setVisibility(View.GONE);
        Feedback.status(ui.status, getString(R.string.loading), false);
        ui.retry.setVisibility(View.GONE);
        request = RetrofitClient.API.products(null, null);
        var active = request;
        var cache = ProductCache.get(requireContext());
        active.enqueue(new ApiCallback<>() {
            @Override public void success(List<Product> data) {
                if (!current(active)) return;
                offline = false;
                catalogReady = true;
                automatic = null;
                catalog = data;
                cache.replace(data);
                categories();
                render(data);
            }

            @Override public void disconnected(String reason) {
                if (!current(active)) return;
                cache.read(null, data -> {
                    if (!current(active)) return;
                    if (data.isEmpty()) {
                        failure(reason);
                        return;
                    }
                    offline = true;
                    catalogReady = true;
                    automatic = null;
                    catalog = data;
                    categories();
                    render(data);
                });
            }

            @Override public void failure(String message) {
                if (!current(active)) return;
                ui.refresh.setRefreshing(false);
                catalog = java.util.Collections.emptyList();
                ui.chips.removeAllViews();
                ui.categories.removeAllViews();
                ui.products.setAdapter(null);
                ui.banner.setVisibility(View.GONE);
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
                empty(message);
            }
        });
        if (split()) return;
        carouselRequest = RetrofitClient.API.carousel();
        carouselRequest.enqueue(new ApiCallback<>() {
            @Override public void success(CarouselConfig data) {
                resolve(data);
            }

            private void resolve(CarouselConfig data) {
                if (!current(active)) return;
                if (data != null && data.valid()) carousel = data;
                carouselReady = true;
                if (selected != null) return;
                if (!catalogReady && (carousel == null || !"OFF".equals(carousel.mode))) return;
                if (ui.products.getAdapter() instanceof ProductAdapter adapter) {
                    boolean atTop = !ui.products.canScrollVertically(-1);
                    boolean inserting = adapter.getItemViewType(0) == 0;
                    List<Product> next = picks();
                    adapter.updateFeature(next);
                    restorePage(adapter);
                    if (atTop && inserting && !next.isEmpty()) ui.products.scrollToPosition(0);
                }
            }

            @Override public void failure(String message) {
                resolve(null); // 旧服务或断网时优先沿用上次有效配置。
            }
        });
    }

    private boolean current(Call<?> active) {
        return ui != null && request == active && !active.isCanceled();
    }

    private void restorePage(ProductAdapter adapter) {
        if (!catalogReady || !carouselReady || restoredId == 0) return;
        adapter.restorePage(restoredPage, restoredId);
        restoredId = 0;
    }

    private List<Product> picks() {
        if (split() || selected != null || catalog.isEmpty()) return Collections.emptyList();
        if (!catalogReady || !carouselReady) {
            // 等待两路结果时仅沿用已展示且仍在售的商品，不生成新推荐。
            if (carouselReady && carousel != null && "OFF".equals(carousel.mode)) return Collections.emptyList();
            if (ui.products.getAdapter() instanceof ProductAdapter previous) {
                return previous.retainedFeature(catalog);
            }
            return Collections.emptyList();
        }
        if (carousel == null) carousel = new CarouselConfig();
        return carousel.select(catalog, () -> {
            if (automatic == null) automatic = new Interests(requireContext()).rank(catalog, "homePick", 4);
            return automatic;
        });
    }

    private void categories() {
        Set<String> names = new LinkedHashSet<>();
        for (Product product : catalog) names.add(product.category);
        if (!names.contains(selected)) selected = null;
        if (split() && selected == null && !names.isEmpty()) selected = names.iterator().next();
        ui.categories.removeAllViews();
        ui.chips.removeAllViews();
        if (!split()) chip(null);
        for (String name : names) {
            if (!split()) {
                chip(name);
                continue;
            }
            TextView label = new TextView(requireContext());
            int space = getResources().getDimensionPixelSize(R.dimen.space);
            label.setPadding(space / 2, space, space / 2, space);
            label.setGravity(Gravity.CENTER);
            label.setSelected(name.equals(selected));
            label.setTypeface(null, name.equals(selected) ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            label.setText(name);
            label.setMaxLines(3);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
            label.setTextSize(13);
            label.setTextColor(requireContext().getColor(name.equals(selected) ? R.color.brand : R.color.secondary));
            label.setBackgroundResource(name.equals(selected) ? R.drawable.bg_category_selected : R.color.page);
            label.setOnClickListener(v -> {
                selected = name;
                categories();
                render(catalog);
            });
            ui.categories.addView(label, -1, -2);
        }
    }

    private void chip(String name) {
        Chip chip = new Chip(requireContext());
        chip.setId(View.generateViewId());
        chip.setText(name == null ? getString(R.string.all) : name);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipStrokeWidth(0);
        chip.setChipBackgroundColorResource(R.color.chip_fill);
        chip.setTextColor(androidx.core.content.ContextCompat.getColorStateList(requireContext(), R.color.nav_color));
        chip.setChecked(Objects.equals(name, selected));
        chip.setOnClickListener(v -> {
            selected = name;
            render(catalog);
        });
        ui.chips.addView(chip);
    }

    private void empty(String message) {
        if (!split()) return;
        ui.status.setVisibility(View.GONE);
        ui.retry.setVisibility(View.GONE);
        boolean warning = !message.equals(getString(R.string.empty));
        ui.emptyText.setCompoundDrawablesWithIntrinsicBounds(0, warning ? 0 : R.drawable.ic_package, 0, 0);
        Feedback.status(ui.emptyText, message, warning);
        ui.emptyPanel.setVisibility(View.VISIBLE);
        ui.reload.setOnClickListener(v -> load());
    }

    private void render(List<Product> data) {
        List<Product> visible = data.stream().filter(p -> selected == null || selected.equals(p.category))
                .collect(Collectors.toList());
        ui.refresh.setRefreshing(false);
        ui.retry.setVisibility(offline || visible.isEmpty() ? View.VISIBLE : View.GONE);
        ui.status.setVisibility(offline || visible.isEmpty() ? View.VISIBLE : View.GONE);
        Feedback.status(ui.status, getString(offline ? R.string.cached_goods : R.string.empty), offline);
        ui.emptyPanel.setVisibility(View.GONE);
        if (visible.isEmpty()) empty(getString(R.string.empty));
        ui.banner.setVisibility(split() && !visible.isEmpty() ? View.VISIBLE : View.GONE);
        ui.banner.setText(selected + "  ·  精选好物");
        ProductAdapter adapter = new ProductAdapter(visible, picks(), !offline);
        String filter = String.valueOf(selected);
        int anchor = -1, offset = 0;
        if (filter.equals(lastFilter) && ui.products.getLayoutManager() instanceof GridLayoutManager oldGrid) {
            scroll = oldGrid.onSaveInstanceState();
            // 同一分类刷新时，首行增减不能改变当前可见的商品行。
            if (!split() && ui.products.getAdapter() instanceof ProductAdapter oldAdapter) {
                adapter.restoreFeature(oldAdapter);
                int first = oldGrid.findFirstVisibleItemPosition();
                int delta = adapter.getItemViewType(0) - oldAdapter.getItemViewType(0);
                if (first > 0 && delta != 0 && oldGrid.findViewByPosition(first) != null) {
                    offset = oldGrid.getDecoratedTop(oldGrid.findViewByPosition(first));
                    anchor = first + delta;
                    scroll = null;
                }
            }
        }
        lastFilter = filter;
        var config = getResources().getConfiguration();
        int railWidth = Math.round(getResources().getDimension(R.dimen.category_width)
                / getResources().getDisplayMetrics().density);
        int width = config.screenWidthDp - (split() ? railWidth : 0);
        int columns = !split() ? 2 : visible.size() == 1 ? 1 : Math.max(1, Math.min(4, (int) (width / (156 * Math.max(1f, config.fontScale)))));
        GridLayoutManager grid = new GridLayoutManager(requireContext(), columns);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) { return adapter.getItemViewType(position) == 1 ? columns : 1; }
        });
        restorePage(adapter);
        adapter.onFeatureShown(shown -> {
            if (ui == null || ui.products.getAdapter() != adapter || !isResumed()
                    || !catalogReady || !carouselReady || recorded || shown != automatic) return;
            new Interests(requireContext()).recordShown("homePick", shown);
            recorded = true;
        });
        ui.products.setLayoutManager(grid);
        ui.products.setAdapter(adapter);
        if (anchor >= 0) grid.scrollToPositionWithOffset(anchor, offset);
        if (scroll != null) {
            grid.onRestoreInstanceState(scroll);
            scroll = null;
        }
        ui.products.setAlpha(.4f);
        ui.products.animate().alpha(1f).setDuration(240).start();
    }

    @Override public void onDestroyView() {
        if (request != null) request.cancel();
        if (carouselRequest != null) carouselRequest.cancel();
        ui = null;
        super.onDestroyView();
    }
}
