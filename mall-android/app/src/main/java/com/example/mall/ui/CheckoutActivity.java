package com.example.mall.ui;

import android.os.Bundle;
import android.text.*;
import android.view.View;
import android.widget.Toast;
import com.example.mall.R;
import com.example.mall.databinding.ActivityCheckoutBinding;
import com.example.mall.model.Product;
import com.example.mall.model.ShopModels.*;
import com.example.mall.network.*;
import java.math.BigDecimal;
import java.util.UUID;
import retrofit2.Call;

public class CheckoutActivity extends ShoppingScreen {
    private ActivityCheckoutBinding ui;
    private Product product;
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
        if (state == null) ui.quantity.setText("1");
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

    private int quantity() {
        try { return Integer.parseInt(ui.quantity.getText().toString()); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private void updateTotal() {
        if (product == null) return;
        int count = quantity();
        boolean valid = count > 0 && count <= product.stock;
        ui.quantity.setError(valid ? null : "请输入库存范围内的正整数");
        ui.total.setText(getString(R.string.total, product.price.multiply(BigDecimal.valueOf(count))));
        ui.submit.setEnabled(valid && !submitting);
        ui.submit.setAlpha(ui.submit.isEnabled() ? 1f : .45f);
    }

    private void submit() {
        if (submitting || product == null) return;
        Submit input = new Submit();
        input.productId = product.id;
        input.quantity = quantity();
        input.requestId = requestId;
        input.receiver = ui.receiver.getText().toString().trim();
        input.phone = ui.phone.getText().toString().trim();
        input.address = ui.address.getText().toString().trim();
        if (input.receiver.isEmpty() || input.phone.isEmpty() || input.address.isEmpty()) {
            Toast.makeText(this, "请填写完整的收货信息", Toast.LENGTH_SHORT).show();
            return;
        }
        submitting = true;
        updateTotal();
        ui.submit.setText("提交中…");
        var call = RetrofitClient.API.checkout(input);
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Order data) {
                Toast.makeText(CheckoutActivity.this, "下单成功，订单号 " + data.orderNo, Toast.LENGTH_LONG).show();
                finish();
            }
            @Override public void failure(String message) {
                submitting = false;
                ui.submit.setText(R.string.order_submit);
                updateTotal();
                Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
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
