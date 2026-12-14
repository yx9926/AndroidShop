package com.example.mall.ui.catalog;

import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import androidx.core.view.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.mall.R;
import com.example.mall.adapter.ProductAdapter;
import com.example.mall.databinding.FragmentCatalogBinding;
import com.example.mall.db.ProductCache;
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
    private List<Product> catalog = Collections.emptyList();
    private String selected, keyword = "";
    private boolean offline;
    private String lastFilter;
    private android.os.Parcelable scroll;

    public HomeFragment() { super(R.layout.fragment_catalog); }
    boolean split() { return false; }

    @Override public void onViewCreated(View view, Bundle state) {
        ui = FragmentCatalogBinding.bind(view);
        if (state != null) {
            scroll = androidx.core.os.BundleCompat.getParcelable(state, "grid", android.os.Parcelable.class);
            selected = state.getString("category");
            keyword = state.getString("query", "");
        }
        ui.searchBar.setVisibility(split() ? View.GONE : View.VISIBLE);
        ui.filters.setVisibility(split() ? View.GONE : View.VISIBLE);
        ui.rail.setVisibility(split() ? View.VISIBLE : View.GONE);
        ui.refresh.setColorSchemeResources(R.color.brand);
        ui.refresh.setOnRefreshListener(() -> load(true));
        ui.retry.setOnClickListener(v -> load(true));
        ui.search.setOnClickListener(v -> search());
        ui.keyword.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            search();
            return true;
        });
        ui.keyword.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable text) {
                if (text.length() == 0 && !keyword.isEmpty()) search();
            }
        });
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (ui != null && ui.products.getLayoutManager() != null) {
            out.putParcelable("grid", ui.products.getLayoutManager().onSaveInstanceState());
        }
        out.putString("category", selected);
        out.putString("query", keyword);
    }

    @Override public void onResume() {
        super.onResume();
        load(true);
    }

    private void search() {
        keyword = ui.keyword.getText().toString().trim();
        ui.keyword.clearFocus();
        WindowCompat.getInsetsController(requireActivity().getWindow(), ui.keyword)
                .hide(WindowInsetsCompat.Type.ime());
        load(keyword.isEmpty());
    }

    private void load(boolean full) {
        if (request != null) request.cancel();
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setText(R.string.loading);
        ui.retry.setVisibility(View.GONE);
        String query = full ? null : keyword;
        request = RetrofitClient.API.products(null, query);
        var active = request;
        var cache = ProductCache.get(requireContext());
        active.enqueue(new ApiCallback<>() {
            @Override public void success(List<Product> data) {
                offline = false;
                if (full) {
                    catalog = data;
                    cache.replace(data);
                    categories();
                    if (!keyword.isEmpty()) {
                        load(false);
                        return;
                    }
                }
                render(data);
            }

            @Override public void disconnected() {
                cache.read(null, data -> {
                    if (ui == null || request != active || active.isCanceled()) return;
                    if (data.isEmpty()) {
                        failure(getString(R.string.failed));
                        return;
                    }
                    offline = true;
                    catalog = data;
                    categories();
                    render(data.stream().filter(p -> p.name.toLowerCase(Locale.ROOT)
                            .contains(keyword.toLowerCase(Locale.ROOT))).collect(Collectors.toList()));
                });
            }

            @Override public void failure(String message) {
                ui.refresh.setRefreshing(false);
                ui.products.setAdapter(null);
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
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
            label.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
            label.setTextSize(13);
            label.setTextColor(requireContext().getColor(name.equals(selected) ? R.color.brand : R.color.secondary));
            label.setBackgroundColor(requireContext().getColor(name.equals(selected) ? R.color.card : R.color.page));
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
            if (offline || !keyword.isEmpty()) load(keyword.isEmpty());
            else render(catalog);
        });
        ui.chips.addView(chip);
    }

    private void render(List<Product> data) {
        List<Product> visible = data.stream().filter(p -> selected == null || selected.equals(p.category))
                .collect(Collectors.toList());
        ui.refresh.setRefreshing(false);
        ui.retry.setVisibility(offline || visible.isEmpty() ? View.VISIBLE : View.GONE);
        ui.status.setVisibility(offline || visible.isEmpty() ? View.VISIBLE : View.GONE);
        ui.status.setText((offline ? "离线缓存 · 价格和库存以联网后为准" : "")
                + (visible.isEmpty() ? " 暂无匹配商品" : ""));
        Product feature = !split() && selected == null && keyword.isEmpty()
                ? visible.stream().filter(p -> p.stock > 0).max(Comparator.comparingInt(p -> p.sales)).orElse(null)
                : null;
        String filter = selected + "\n" + keyword;
        if (filter.equals(lastFilter) && ui.products.getLayoutManager() != null) {
            scroll = ui.products.getLayoutManager().onSaveInstanceState();
        }
        lastFilter = filter;
        var config = getResources().getConfiguration();
        int railWidth = Math.round(getResources().getDimension(R.dimen.category_width)
                / getResources().getDisplayMetrics().density);
        int width = config.screenWidthDp - (split() ? railWidth : 0);
        int columns = Math.max(1, Math.min(4, (int) (width / (156 * Math.max(1f, config.fontScale)))));
        GridLayoutManager grid = new GridLayoutManager(requireContext(), columns);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) { return feature != null && position == 0 ? columns : 1; }
        });
        ui.products.setLayoutManager(grid);
        ui.products.setAdapter(new ProductAdapter(visible, feature, !offline));
        if (scroll != null) {
            grid.onRestoreInstanceState(scroll);
            scroll = null;
        }
        ui.products.setAlpha(.4f);
        ui.products.animate().alpha(1f).setDuration(250).start();
    }

    @Override public void onDestroyView() {
        if (request != null) request.cancel();
        ui = null;
        super.onDestroyView();
    }
}
