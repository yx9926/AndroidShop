package com.example.mall.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import android.text.*;
import android.view.View;
import android.widget.Toast;
import com.example.mall.R;
import com.example.mall.databinding.ActivityCheckoutBinding;
import com.example.mall.model.CartLine;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.model.Order;
import com.example.mall.model.Product;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.order.OrderListActivity;
import com.example.mall.ui.shared.AddressForm;
import com.example.mall.ui.shared.Receipt;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import retrofit2.Call;

public class CheckoutActivity extends ShoppingScreen {
    private ActivityCheckoutBinding ui;
    private Product product;
    private List<Long> cartIds;
    private BigDecimal total;
    private String requestId;
    private Call<?> pending;
    private boolean submitting;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityCheckoutBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        requestId = state == null ? UUID.randomUUID().toString() : state.getString("requestId");
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> load());
        ui.submit.setOnClickListener(v -> submit());
        long[] ids = getIntent().getLongArrayExtra("cartItemIds");
        if (ids != null) cartIds = Arrays.stream(ids).boxed().collect(Collectors.toList());
        if (state == null) ui.quantity.setText("1");
        AddressForm.fill(ui.shipping, true);
        ui.quantity.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable value) { updateTotal(); }
        });
        load();
    }

    private void load() {
        ui.body.setVisibility(View.GONE);
        ui.retry.setVisibility(View.GONE);
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setText(R.string.loading);
        ui.submit.setEnabled(false);
        ui.quantityBox.setVisibility(cartIds == null ? View.VISIBLE : View.GONE);
        if (cartIds != null) {
            loadCart();
            return;
        }
        var call = RetrofitClient.API.detail(getIntent().getLongExtra("productId", 0));
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Product data) {
                product = data;
                ui.body.setVisibility(View.VISIBLE);
                ui.status.setVisibility(View.GONE);
                ui.name.setText(data.name);
                ui.info.setText(getString(R.string.price, data.price) + " · 库存 " + data.stock);
                updateTotal();
            }
            @Override public void failure(String message) {
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadCart() {
        var call = RetrofitClient.API.cart();
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<CartLine> lines) {
                Set<Long> ids = new HashSet<>(cartIds);
                List<CartLine> selected = lines.stream().filter(l -> ids.contains(l.id)).collect(Collectors.toList());
                if (selected.isEmpty() || selected.size() != cartIds.size()
                        || selected.stream().anyMatch(l -> !l.checked || !l.available())) {
                    failure("商品状态已变化，请返回购物车重新选择");
                    return;
                }
                ui.items.removeAllViews();
                total = BigDecimal.ZERO;
                for (CartLine line : selected) {
                    Receipt.add(ui.items, line.name, line.cover, line.price, line.quantity);
                    total = total.add(line.price.multiply(BigDecimal.valueOf(line.quantity)));
                }
                ui.name.setText(R.string.order_items);
                ui.info.setVisibility(View.GONE);
                ui.body.setVisibility(View.VISIBLE);
                ui.status.setVisibility(View.GONE);
                updateTotal();
            }
            @Override public void failure(String message) {
                ui.status.setText(message);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    private int quantity() {
        try { return Integer.parseInt(ui.quantity.getText().toString()); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private void updateTotal() {
        boolean valid = true;
        if (cartIds == null) {
            if (product == null) return;
            int count = quantity();
            valid = count > 0 && count <= product.stock;
            ui.quantity.setError(valid ? null : "请输入库存范围内的正整数");
            total = product.price.multiply(BigDecimal.valueOf(count));
        }
        if (total == null) return;
        ui.total.setText(getString(R.string.total, total));
        ui.submit.setEnabled(valid && !submitting);
    }

    private void submit() {
        if (submitting || total == null || !ui.submit.isEnabled()) return;
        CheckoutRequest input = new CheckoutRequest();
        if (cartIds == null) {
            input.productId = product.id;
            input.quantity = quantity();
        } else {
            input.cartItemIds = cartIds;
        }
        input.requestId = requestId;
        input.expectedTotal = total;
        if (!AddressForm.read(ui.shipping, input)) return;
        submitting = true;
        updateTotal();
        ui.submit.setText("提交中…");
        lockForm(true);
        var call = RetrofitClient.API.checkout(input);
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Order data) {
                Toast.makeText(CheckoutActivity.this, "下单成功", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(CheckoutActivity.this, OrderListActivity.class));
                finish();
            }
            @Override public void failure(String message) {
                submitting = false;
                lockForm(false);
                ui.submit.setText(R.string.order_submit);
                updateTotal();
                Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_LONG).show();
                if (message.contains("金额已变化")) load();
            }
        });
    }

    private void lockForm(boolean locked) {
        ui.progress.setVisibility(locked ? View.VISIBLE : View.GONE);
        ui.quantity.setEnabled(!locked);
        ui.shipping.receiver.setEnabled(!locked);
        ui.shipping.phone.setEnabled(!locked);
        ui.shipping.address.setEnabled(!locked);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("requestId", requestId);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        if (pending != null) pending.cancel();
        super.onDestroy();
    }
}
