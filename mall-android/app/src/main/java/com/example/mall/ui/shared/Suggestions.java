package com.example.mall.ui.shared;

import android.view.View;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import com.example.mall.databinding.ItemProductBinding;
import java.util.function.Consumer;
import com.example.mall.adapter.ProductAdapter;
import com.example.mall.model.Product;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import java.util.List;
import retrofit2.Call;

public final class Suggestions {
    public static Call<?> profile(View heading, LinearLayout rows, View end) {
        return rows(heading, rows, end, "profilePicks", () -> {});
    }

    public static Call<?> rows(View heading, LinearLayout rows, View end, String surface, Runnable added) {
        return request(heading, surface, picks -> {
            rows.removeAllViews();
            int visibility = picks.isEmpty() ? View.GONE : View.VISIBLE;
            rows.setVisibility(visibility);
            end.setVisibility(visibility);
            var inflater = LayoutInflater.from(rows.getContext());
            for (int i = 0; i < picks.size(); i += 2) {
                var pair = new LinearLayout(rows.getContext());
                pair.setWeightSum(2);
                for (int j = i; j < Math.min(i + 2, picks.size()); j++) {
                    var card = ItemProductBinding.inflate(inflater, pair, false);
                    var params = (LinearLayout.LayoutParams) card.getRoot().getLayoutParams();
                    params.width = 0;
                    params.weight = 1;
                    pair.addView(card.getRoot(), params);
                    ProductAdapter.bindCard(card, picks.get(j), true, added);
                }
                rows.addView(pair, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            }
        });
    }

    private static Call<?> request(View heading, String surface, Consumer<List<Product>> render) {
        var request = RetrofitClient.API.products(null, null);
        request.enqueue(new ApiCallback<>() {
            @Override public void success(List<Product> products) {
                if (request.isCanceled()) return;
                var interests = new Interests(heading.getContext());
                Runnable refresh = () -> {
                    List<Product> picks = interests.recommend(products, surface, 8);
                    heading.setVisibility(picks.isEmpty() ? View.GONE : View.VISIBLE);
                    render.accept(picks);
                };
                heading.setOnClickListener(v -> refresh.run());
                refresh.run();
            }
            @Override public void failure(String message) {}
        });
        return request;
    }
}
