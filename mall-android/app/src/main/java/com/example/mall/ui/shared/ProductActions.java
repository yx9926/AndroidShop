package com.example.mall.ui.shared;

import android.view.View;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.example.mall.R;
import com.example.mall.model.CartChange;
import com.example.mall.model.CartLine;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.ApiConfig;
import com.example.mall.network.RetrofitClient;
import com.google.android.material.snackbar.Snackbar;

public final class ProductActions {
    public static void cover(ImageView icon, String path) {
        String url = path != null && path.startsWith("/api/covers/") ? ApiConfig.BASE_URL + path.substring(1) : null;
        Glide.with(icon).load(url).placeholder(R.drawable.ic_package).error(R.drawable.ic_package).into(icon);
    }

    public static void add(View button, long id) {
        add(button, id, 1, () -> {});
    }

    public static void add(View button, long id, int quantity, Runnable updated) {
        button.animate().scaleX(.93f).scaleY(.93f).setDuration(100).withEndAction(() ->
                button.animate().scaleX(1f).scaleY(1f).setDuration(150).start()).start();
        button.setEnabled(false);
        button.setTag(id);
        CartChange input = new CartChange();
        input.productId = id;
        input.quantity = quantity;
        RetrofitClient.API.add(input).enqueue(new ApiCallback<>() {
            private void finish(String text) {
                if (Long.valueOf(id).equals(button.getTag())) button.setEnabled(true);
                if (!button.isAttachedToWindow() || !button.hasWindowFocus()) return;
                View anchor = button.getRootView().findViewById(R.id.navigation);
                if (anchor == null) anchor = button.getRootView().findViewById(R.id.bottomActions);
                Snackbar message = Snackbar.make(button, text, Snackbar.LENGTH_SHORT);
                if (anchor != null) message.setAnchorView(anchor);
                message.show();
            }
            @Override public void success(CartLine line) { finish("已加入购物车"); updated.run(); }
            @Override public void failure(String message) {
                if (Long.valueOf(id).equals(button.getTag())) button.setEnabled(true);
                Feedback.error(button, message);
            }
        });
    }
}
