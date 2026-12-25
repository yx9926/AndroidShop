package com.example.mall.ui.order;

import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.View;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import com.example.mall.model.Result;
import com.example.mall.R;
import com.example.mall.databinding.ActivityOrderDetailBinding;
import com.example.mall.model.Order;
import com.example.mall.model.OrderItem;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.shared.Receipt;
import com.example.mall.ui.shared.PriceFormatter;
import java.util.function.LongFunction;
import retrofit2.Call;

public class OrderDetailActivity extends ShoppingScreen {
    private ActivityOrderDetailBinding ui;
    private Call<?> request;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityOrderDetailBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> load());
        ui.toolbar.getMenu().add("刷新").setOnMenuItemClickListener(item -> {
            if (!submitting) load();
            return true;
        }).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!submitting) load();
    }

    private boolean submitting;

    private void showProgress(Order order) {
        ui.orderState.setText(order.status == null ? "历史订单" : order.status);
        StringBuilder history = new StringBuilder();
        String[] dates = {order.paidAt, order.shippedAt, order.receivedAt, order.completedAt};
        String[] labels = {"付款", "发货", "收货", "完成"};
        for (int i = dates.length - 1; i >= 0; i--) {
            if (dates[i] != null) history.append(labels[i]).append("    ").append(Receipt.time(dates[i])).append('\n');
        }
        if (order.discount != null) history.append("优惠券已抵扣 ¥").append(order.discount).append("\n");
        if (order.refundReason != null) history.append("退款原因  ").append(order.refundReason).append("\n");
        if (order.refundResult != null) history.append(order.refundResult).append("\n");
        if (order.closedAt != null) history.append("关闭  ").append(Receipt.time(order.closedAt));
        ui.history.setText(history.toString().trim());
        ui.history.setVisibility(history.length() == 0 ? View.GONE : View.VISIBLE);
        ui.advance.setVisibility(View.GONE);
        ui.advance.setOnClickListener(null);
        switch (order.status == null ? "" : order.status) {
            case "已取消" -> ui.guidance.setText(order.closeReason == null ? "订单已取消" : order.closeReason);
            case "退款审核中" -> ui.guidance.setText("整单退款申请已提交，请等待商家审核。");
            case "已退款" -> ui.guidance.setText("模拟退款 ¥" + order.total + " 已完成");
            case "待付款" -> offer(order, RetrofitClient.API::pay, "模拟付款", "确认支付 ¥" + order.total.toPlainString() + "？模拟付款不会扣款，下单 30 分钟后未付款将自动取消。");
            case "待发货" -> ui.guidance.setText("付款成功，请等待商家发货。发货后可在消息中心查看通知。");
            case "待收货" -> offer(order, RetrofitClient.API::receive, "确认收货", "确认已收到商品？收货后可完成订单。");
            case "待完成" -> offer(order, RetrofitClient.API::complete, "完成订单", "确认完成此订单？完成后可评价商品。");
            case "已完成" -> ui.guidance.setText("订单已完成，感谢您的购买。");
            default -> ui.guidance.setText("当前服务未提供可用的订单状态。");
        }
    }

    private void option(String label, Runnable callback) {
        MaterialButton button = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label);
        button.setOnClickListener(v -> { if (!submitting) callback.run(); });
        ui.options.addView(button);
    }

    private void options(Order order) {
        ui.options.removeAllViews();
        if ("待付款".equals(order.status)) {
            option("取消订单", () -> new MaterialAlertDialogBuilder(this).setTitle("确认取消订单？")
                    .setMessage("取消后，未过期的优惠券将退回。").setNegativeButton("保留订单", null)
                    .setPositiveButton("取消订单", (d, w) -> submitOrder(RetrofitClient.API.cancel(order.id))).show());
        }
        if (order.shippedAt != null) option("查看模拟物流", () -> {
            var sent = java.time.LocalDateTime.parse(order.shippedAt);
            var end = order.receivedAt == null ? java.time.LocalDateTime.now() : java.time.LocalDateTime.parse(order.receivedAt);
            if (order.closedAt != null && order.receivedAt == null) end = java.time.LocalDateTime.parse(order.closedAt);
            StringBuilder text = new StringBuilder("●  仓库已发出    " + Receipt.time(order.shippedAt));
            String[] route = {"分拨中心已揽收", "运输途中", "到达目的地，正在派送"};
            for (int i = 0; i < route.length; i++) {
                var time = sent.plusMinutes((i + 1) * 5L);
                if (!time.isAfter(end)) text.append("\n\n●  ").append(route[i]).append("    ").append(Receipt.time(time.toString()));
            }
            if (order.receivedAt != null) text.append("\n\n●  已签收    ").append(Receipt.time(order.receivedAt));
            else if (order.closedAt != null) text.append("\n\n●  退款后停止配送");
            new MaterialAlertDialogBuilder(this).setTitle("模拟物流").setMessage(text)
                    .setPositiveButton("知道了", null).show();
        });
        if ("已完成".equals(order.status) && order.items != null) {
            for (var item : order.items) {
                if (item.reviewed) {
                    option("已评价 · " + item.name, () -> {});
                    ui.options.getChildAt(ui.options.getChildCount() - 1).setEnabled(false);
                } else option("评价 · " + item.name, () -> feedback(order, item));
            }
        }
        if (order.paidAt != null && order.closedAt == null && !"退款审核中".equals(order.status))
            option("申请整单退款", () -> feedback(order, null));
    }

    private void feedback(Order order, OrderItem item) {
        boolean review = item != null;
        var panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space);
        panel.setPadding(pad, pad, pad, 0);
        var stars = new RatingBar(this);
        stars.setNumStars(5);
        stars.setStepSize(1);
        stars.setRating(5);
        if (review) panel.addView(stars, -2, -2);
        var input = new EditText(this);
        input.setBackgroundResource(R.drawable.bg_input);
        input.setPadding(pad, pad, pad, pad);
        input.setHint(review ? "分享真实使用感受" : "请填写退款原因");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(review ? 255 : 200)});
        input.setMinLines(3);
        panel.addView(input);
        var problem = new TextView(this);
        problem.setVisibility(View.GONE);
        panel.addView(problem);
        var dialog = new MaterialAlertDialogBuilder(this).setTitle(review ? "商品评价" : "申请退款 ¥" + order.total)
                .setView(panel).setNegativeButton("取消", null).setPositiveButton("确认提交", null).show();
        dialog.getButton(-1).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty() || review && stars.getRating() < 1) {
                input.setError(review ? "请评分并填写评价" : "请填写原因");
                return;
            }
            if (submitting) return;
            submitting = true;
            problem.setVisibility(View.GONE);
            dialog.setCancelable(false);
            dialog.getButton(-1).setEnabled(false);
            dialog.getButton(-1).setText("提交中…");
            dialog.getButton(-2).setEnabled(false);
            input.setEnabled(false);
            stars.setEnabled(false);
            if (review) {
                sendFeedback(RetrofitClient.API.review(order.id, item.productId, (int)stars.getRating(), text),
                        dialog, problem, input, stars, () -> {
                            item.reviewed = true;
                            options(order);
                            Toast.makeText(this, "评价已发布", Toast.LENGTH_SHORT).show();
                        });
            } else {
                sendFeedback(RetrofitClient.API.refund(order.id, text), dialog, problem, input, stars, this::load);
            }
        });
    }

    private <T> void sendFeedback(Call<Result<T>> call, androidx.appcompat.app.AlertDialog dialog,
                                  TextView problem, EditText input, RatingBar stars, Runnable done) {
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(T data) {
                submitting = false;
                dialog.dismiss();
                done.run();
            }
            @Override public void failure(String message) {
                submitting = false;
                dialog.setCancelable(true);
                dialog.getButton(-1).setEnabled(true);
                dialog.getButton(-1).setText("重新提交");
                dialog.getButton(-2).setEnabled(true);
                input.setEnabled(true);
                stars.setEnabled(true);
                problem.setVisibility(View.VISIBLE);
                Feedback.status(problem, message, true);
            }
        });
    }

    private void offer(Order order, LongFunction<Call<Result<Order>>> action, String title, String message) {
        ui.guidance.setText(message);
        ui.advance.setVisibility(View.VISIBLE);
        ui.advance.setEnabled(true);
        ui.advance.setText(title);
        ui.advance.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(title + "？")
                .setMessage(message + "\n\n订单号 " + order.orderNo)
                .setNegativeButton("取消", null)
                .setPositiveButton("确认", (dialog, which) -> submitOrder(action.apply(order.id)))
                .show());
    }

    private void submitOrder(Call<Result<Order>> call) {
        if (submitting) return;
        submitting = true;
        ui.advance.setEnabled(false);
        ui.advance.setText("处理中…");
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Order updated) {
                submitting = false;
                load();
                ui.orderScroll.smoothScrollTo(0, 0);
                ui.orderState.announceForAccessibility("订单状态已更新为" + updated.status);
            }
            @Override public void failure(String message) {
                submitting = false;
                Feedback.error(ui.getRoot(), message);
                load();
            }
        });
    }

    private void load() {
        if (request != null) request.cancel();
        ui.status.setVisibility(View.VISIBLE);
        ui.body.setVisibility(View.GONE);
        ui.advance.setVisibility(View.GONE);
        Feedback.status(ui.status, "正在加载订单…", false);
        ui.retry.setVisibility(View.GONE);
        var call = RetrofitClient.API.order(getIntent().getLongExtra("orderId", 0));
        request = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Order order) {
                ui.body.setVisibility(View.VISIBLE);
                ui.items.removeAllViews();
                showProgress(order);
                options(order);
                ui.status.setVisibility(View.GONE);
                ui.number.setText(getString(R.string.order_no, order.orderNo));
                ui.time.setText("下单  " + Receipt.time(order.createdAt));
                ui.receiver.setText(order.receiver + "　" + order.phone);
                ui.address.setText(order.address);
                for (OrderItem line : order.items) {
                    Receipt.add(ui.items, line.name, line.cover, line.price, line.quantity);
                }
                PriceFormatter.setTotal(ui.total, order.total);
            }
            @Override public void failure(String message) {
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
