package com.example.mall.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.text.*;
import android.view.View;
import android.widget.Toast;
import com.example.mall.R;
import com.example.mall.databinding.ActivityCheckoutBinding;
import com.example.mall.model.CartLine;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.model.Order;
import com.example.mall.model.Coupon;
import com.example.mall.model.Product;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.order.OrderListActivity;
import com.example.mall.ui.shared.AddressForm;
import com.example.mall.ui.shared.Receipt;
import com.example.mall.ui.shared.PriceFormatter;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import retrofit2.Call;

public class CheckoutActivity extends ShoppingScreen {
    private ActivityCheckoutBinding ui;
    private Product product;
    private List<Long> cartIds;
    private BigDecimal total, payable;
    private List<Coupon> wallet = Collections.emptyList();
    private Coupon selected;
    private long preference = -1;
    private Call<?> couponRequest;
    private boolean walletReady, walletUnavailable;
    private final Map<Long, BigDecimal> expectedPrices = new TreeMap<>();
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
        if (state == null) ui.quantity.setText(String.valueOf(getIntent().getIntExtra("quantity", 1)));
        AddressForm.fill(ui.shipping, true);
        ui.selectAddress.setOnClickListener(v -> AddressForm.choose(this, ui.shipping));
        if (state != null) preference = state.getLong("preference", -1);
        ui.coupon.setOnClickListener(v -> chooseCoupon());
        refreshCoupons();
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
        Feedback.status(ui.status, getString(R.string.loading), false);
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
                PriceFormatter.setPrice(ui.info, data.price);
                ui.info.append("  ·  库存 " + data.stock);
                updateTotal();
            }
            @Override public void failure(String message) {
                Feedback.status(ui.status, message, true);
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
                expectedPrices.clear();
                for (CartLine line : selected) {
                    expectedPrices.put(line.id, line.price);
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
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    private int quantity() {
        try { return Integer.parseInt(ui.quantity.getText().toString()); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private void refreshCoupons() {
        walletReady = false;
        walletUnavailable = false;
        ui.coupon.setText("正在查询优惠券…");
        ui.submit.setEnabled(false);
        var call = RetrofitClient.API.coupons();
        couponRequest = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Coupon> data) {
                wallet = data;
                walletReady = true;
                updateTotal();
            }
            @Override public void failure(String message) {
                walletReady = true;
                wallet = Collections.emptyList();
                walletUnavailable = true;
                updateTotal();
                Feedback.error(ui.getRoot(), "优惠券暂时无法加载，当前为原价，点优惠券可重试");
            }
        });
    }

    private List<Coupon> eligible() {
        return wallet.stream().filter(c -> "可用".equals(c.state) && total.compareTo(c.thresholdAmount) >= 0)
                .sorted(Comparator.comparing((Coupon c) -> c.amount).reversed()).collect(Collectors.toList());
    }

    private void chooseCoupon() {
        if (total == null || submitting || !walletReady) return;
        if (walletUnavailable) { refreshCoupons(); return; }
        var valid = eligible();
        List<String> choices = new ArrayList<>(Arrays.asList("自动选最优惠", "不使用优惠券"));
        for (Coupon c : valid) choices.add(c.label() + "  ·  " + c.expiresAt.substring(0, 10) + " 到期");
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("选择优惠券")
                .setItems(choices.toArray(new String[0]), (dialog, index) -> {
                    preference = index == 0 ? -1L : index == 1 ? 0L : valid.get(index - 2).id;
                    updateTotal();
                }).show();
    }

    private void updateTotal() {
        boolean valid = true;
        if (cartIds == null) {
            if (product == null) return;
            int count = quantity();
            valid = count > 0 && count <= product.stock;
            ui.quantity.setError(valid ? null : product.stock < 1 ? "商品暂时缺货" : "购买数量请填写 1 到 " + product.stock + " 之间的整数");
            total = product.price.multiply(BigDecimal.valueOf(count));
        }
        if (total == null) return;
        selected = eligible().stream().filter(c -> preference == -1 || c.id == preference).findFirst().orElse(null);
        payable = selected == null ? total : total.subtract(selected.amount);
        ui.coupon.setText(!walletReady ? "正在查询优惠券…" : walletUnavailable ? "优惠券未加载 · 点此重试" : selected == null
                ? (preference == 0 ? "不使用优惠券" : "暂无适用优惠券")
                : "优惠券  ·  " + selected.label() + "     已省 ¥" + selected.amount);
        PriceFormatter.setTotal(ui.total, payable);
        ui.submit.setEnabled(walletReady && valid && !submitting);
    }

    private void submit() {
        if (submitting || total == null || !ui.submit.isEnabled()) return;
        CheckoutRequest input = new CheckoutRequest();
        if (cartIds == null) {
            input.productId = product.id;
            input.quantity = quantity();
        } else {
            input.cartItemIds = cartIds;
            input.expectedPrices = new TreeMap<>(expectedPrices);
        }
        input.requestId = requestId;
        input.expectedTotal = payable;
        input.couponId = selected == null ? null : selected.id;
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
                Feedback.error(ui.getRoot(), message);
                if (message.contains("优惠券")) refreshCoupons();
                if (message.contains("金额已变化")) { product = null; total = null; load(); }
            }
        });
    }

    private void lockForm(boolean locked) {
        ui.progress.setVisibility(locked ? View.VISIBLE : View.GONE);
        ui.selectAddress.setEnabled(!locked);
        ui.quantity.setEnabled(!locked);
        ui.shipping.receiver.setEnabled(!locked);
        ui.shipping.phone.setEnabled(!locked);
        ui.shipping.address.setEnabled(!locked);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putLong("preference", preference);
        out.putString("requestId", requestId);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        if (couponRequest != null) couponRequest.cancel();
        if (pending != null) pending.cancel();
        super.onDestroy();
    }
}
