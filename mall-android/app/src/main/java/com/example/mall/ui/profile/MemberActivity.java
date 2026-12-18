package com.example.mall.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.View;
import com.example.mall.R;
import com.example.mall.databinding.*;
import com.example.mall.model.*;
import com.example.mall.network.ApiCallback;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.order.OrderDetailActivity;
import com.example.mall.ui.shared.Receipt;
import java.util.List;
import retrofit2.Call;
import static com.example.mall.network.RetrofitClient.API;

public class MemberActivity extends ShoppingScreen {
    private ActivityMemberBinding ui;
    private Call<?> pending;
    private boolean wallet;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityMemberBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        wallet = getIntent().getBooleanExtra("wallet", false);
        ui.toolbar.setTitle(wallet ? "我的优惠券" : "消息中心");
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        ui.toolbar.getMenu().add("刷新").setOnMenuItemClickListener(item -> { load(); return true; });
        load();
    }

    private ItemMemberBinding card(String title, String body, String action, View.OnClickListener listener) {
        var row = ItemMemberBinding.inflate(getLayoutInflater(), ui.rows, true);
        row.headline.setText(title);
        row.summary.setText(body);
        row.action.setText(action);
        row.action.setVisibility(listener == null ? View.GONE : View.VISIBLE);
        row.action.setOnClickListener(listener);
        return row;
    }

    private void message(String text, boolean retry) {
        ui.rows.removeAllViews();
        var row = card(text, "", "重新加载", retry ? v -> load() : null);
        if (retry) Feedback.status(row.headline, text, true);
    }

    private void load() {
        if (pending != null) pending.cancel();
        message(wallet ? "正在加载优惠券…" : "正在加载消息…", false);
        if (wallet) { coupons(API.coupons()); return; }
        var call = API.messages();
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Notice> data) {
                ui.rows.removeAllViews();
                if (data.isEmpty()) message(getString(R.string.empty), false);
                for (Notice n : data) {
                    var row = card(n.content, Receipt.time(n.createdAt), n.orderId == null ? "查看优惠券" : "查看订单",
                            v -> startActivity(n.orderId == null ? new Intent(MemberActivity.this, MemberActivity.class).putExtra("wallet", true)
                                    : new Intent(MemberActivity.this, OrderDetailActivity.class).putExtra("orderId", n.orderId)));
                    if (!n.seen) row.headline.setTextColor(getColor(R.color.brand));
                }
                if (data.stream().anyMatch(n -> !n.seen)) {
                    var read = API.readMessages();
                    pending = read;
                    read.enqueue(new ApiCallback.Empty() {
                        @Override public void success(Void ignored) {}
                        @Override public void failure(String message) { Feedback.error(ui.getRoot(), "消息已打开，已读状态暂未同步"); }
                    });
                }
            }
            @Override public void failure(String error) { message(error, true); }
        });
    }

    private void coupons(Call<Result<List<Coupon>>> call) {
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Coupon> list) {
                ui.rows.removeAllViews();
                if (list.isEmpty()) message(getString(R.string.empty), false);
                for (String state : new String[]{"可用","可领取","已使用","已过期"}) {
                    for (Coupon c : list) {
                        if (!state.equals(c.state)) continue;
                        var row = card(c.label(), state + "  ·  有效至 " + Receipt.time(c.expiresAt),
                                "立即领取", state.equals("可领取") ? v -> {
                                    message("正在领取…", false);
                                    coupons(API.claim(c.offerId));
                                } : null);
                        if (state.startsWith("可")) row.headline.setTextColor(getColor(R.color.brand));
                    }
                }
            }
            @Override public void failure(String error) { message(error, true); }
        });
    }

    @Override protected void onDestroy() {
        if (pending != null) pending.cancel();
        super.onDestroy();
    }
}
