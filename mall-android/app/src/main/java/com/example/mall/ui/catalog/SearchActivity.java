package com.example.mall.ui.catalog;

import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.mall.R;
import com.example.mall.adapter.ProductAdapter;
import com.example.mall.databinding.ActivitySearchBinding;
import com.example.mall.db.ProductCache;
import com.example.mall.model.Product;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.shared.Interests;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;
import retrofit2.Call;

public class SearchActivity extends ShoppingScreen {
    private ActivitySearchBinding ui;
    private Interests interests;
    private String kind, query = "";
    private int sort;
    private boolean online, search;
    private Call<?> request;
    private List<Product> results = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivitySearchBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        interests = new Interests(this);
        kind = getIntent().getStringExtra("kind");
        if (kind == null) kind = Interests.SEARCH;
        search = Interests.SEARCH.equals(kind);
        if (state != null) {
            query = state.getString("query", "");
            sort = state.getInt("sort");
        }
        ui.toolbar.setTitle(search ? "搜索商品" : Interests.VISITS.equals(kind) ? "浏览足迹" : "商品收藏");
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.results.setLayoutManager(new GridLayoutManager(this, 2));
        ui.retry.setOnClickListener(v -> load());
        ui.searchPanel.setVisibility(search ? View.VISIBLE : View.GONE);
        ui.searchBar.clearQuery.setOnClickListener(v -> {
            ui.searchBar.keyword.setText("");
            submit();
            ui.searchBar.keyword.requestFocus();
            WindowCompat.getInsetsController(getWindow(), ui.getRoot()).show(WindowInsetsCompat.Type.ime());
        });
        ui.searchBar.keyword.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable text) {
                ui.searchBar.clearQuery.setVisibility(text.length() > 0 ? View.VISIBLE : View.GONE);
            }
        });
        ui.searchBar.search.setOnClickListener(v -> submit());
        ui.searchBar.keyword.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            submit();
            return true;
        });
        ui.smart.setOnClickListener(v -> changeSort(0));
        ui.asc.setOnClickListener(v -> changeSort(1));
        ui.desc.setOnClickListener(v -> changeSort(2));
        if (search && state == null) {
            ui.searchBar.keyword.requestFocus();
            ui.searchBar.keyword.post(() -> WindowCompat.getInsetsController(getWindow(), ui.getRoot())
                    .show(WindowInsetsCompat.Type.ime()));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (!search || request == null) load();
    }

    private void submit() {
        query = ui.searchBar.keyword.getText().toString().trim();
        if (!query.isEmpty()) interests.remember(kind, query);
        ui.searchBar.keyword.clearFocus();
        WindowCompat.getInsetsController(getWindow(), ui.getRoot()).hide(WindowInsetsCompat.Type.ime());
        load();
    }

    private void controls() {
        ui.toolbar.getMenu().clear();
        if (!interests.list(kind).isEmpty()) {
            String title = search ? "清空搜索历史" : Interests.VISITS.equals(kind) ? "清空足迹" : "清空收藏";
            ui.toolbar.getMenu().add(title).setOnMenuItemClickListener(item -> {
                new MaterialAlertDialogBuilder(this).setTitle("确认" + title + "？")
                        .setNegativeButton("取消", null).setPositiveButton("确认", (dialog, which) -> {
                            interests.clear(kind);
                            load();
                        }).show();
                return true;
            });
        }
        ui.recent.removeAllViews();
        if (search && query.isEmpty()) {
            for (String term : interests.list(kind)) {
                Chip chip = new Chip(this);
                chip.setText(term);
                chip.setMaxWidth(getResources().getDisplayMetrics().widthPixels / 2);
                chip.setOnClickListener(v -> { ui.searchBar.keyword.setText(term); submit(); });
                ui.recent.addView(chip);
            }
        }
        ui.recentBar.setVisibility(ui.recent.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    private void load() {
        controls();
        if (request != null) request.cancel();
        ui.retry.setVisibility(View.GONE);
        Feedback.status(ui.status, "正在加载…", false);
        ui.results.setAdapter(null);
        results.clear();
        var call = RetrofitClient.API.products(null, query.isEmpty() ? null : query);
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Product> data) { display(data, true); }
            @Override public void failure(String message) {
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
            }
            @Override public void disconnected(String reason) {
                ProductCache.get(SearchActivity.this).read(null, data -> {
                    if (request != call || call.isCanceled()) return;
                    if (data.isEmpty()) failure(reason);
                    else display(data, false);
                });
            }
        });
    }

    private void display(List<Product> data, boolean live) {
        online = live;
        ui.retry.setVisibility(live ? View.GONE : View.VISIBLE);
        if (search) {
            for (Product p : data) {
                if (live || p.name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) results.add(p);
            }
            var ranked = interests.recommend(results, "searchPicks", 8);
            results.removeAll(ranked);
            results.addAll(0, ranked);
        } else {
            Map<String, Product> index = new HashMap<>();
            for (Product p : data) index.put(String.valueOf(p.id), p);
            for (String id : interests.list(kind)) if (index.containsKey(id)) results.add(index.get(id));
        }
        render();
    }

    private void changeSort(int choice) {
        sort = choice;
        if (ui.results.getAdapter() != null) render();
    }

    private void render() {
        List<Product> rows = new ArrayList<>(results);
        Comparator<Product> price = Comparator.comparing(p -> p.price);
        if (sort != 0) rows.sort(sort == 1 ? price : price.reversed());
        TextView[] tabs = {ui.smart, ui.asc, ui.desc};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setTextColor(getColor(i == sort ? R.color.brand : R.color.secondary));
            tabs[i].setTypeface(null, i == sort ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        String label = search ? (query.isEmpty() ? "为你推荐" : "“" + query + "”") : "最近优先";
        String empty = search && !query.isEmpty() ? "没有找到相关商品，换个关键词试试" : getString(R.string.empty);
        String summary = rows.isEmpty() ? empty : label + " · " + rows.size() + " 件商品";
        Feedback.status(ui.status, online ? summary : rows.isEmpty() ? "本地没有相关商品，联网后再试试" :
                "仅显示已保存的商品 · " + rows.size() + " 件", !online);
        ui.results.setAdapter(new ProductAdapter(rows, null, online));
        ui.results.scrollToPosition(0);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("query", query);
        state.putInt("sort", sort);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
