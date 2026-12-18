package com.example.mall.ui.cart;

import com.example.mall.ui.shared.ScrollFade;
import android.content.Intent;
import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.*;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import com.example.mall.R;
import com.example.mall.adapter.CartAdapter;
import com.example.mall.databinding.*;
import com.example.mall.model.CartChange;
import com.example.mall.model.CartLine;
import com.example.mall.network.ApiCallback;
import com.example.mall.ui.checkout.CheckoutActivity;
import com.example.mall.ui.main.MainActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.math.BigDecimal;
import java.util.*;
import retrofit2.Call;
import static com.example.mall.network.RetrofitClient.API;
import com.example.mall.ui.shared.PriceFormatter;

public class CartFragment extends Fragment implements CartAdapter.Actions {
    private FragmentListBinding ui;
    private final List<CartLine> lines = new ArrayList<>();
    private final CartAdapter adapter = new CartAdapter(lines, this);
    private Call<?> pending;
    private boolean busy;

    public CartFragment() { super(R.layout.fragment_list); }

    @Override public void onViewCreated(View view, Bundle state) {
        ui = FragmentListBinding.bind(view);
        MainActivity host = (MainActivity) requireActivity();
        host.reserveNavigationSpace(this, ui.emptyContent);
        ui.browse.setOnClickListener(v -> host.showHome());
        ui.emptyScroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            ScrollFade.header(ui.intro, y - ui.intro.getTop());
        });
        host.reserveNavigationSpace(this, ui.bar);
        ui.products.setLayoutManager(new LinearLayoutManager(requireContext()));
        ui.products.setAdapter(adapter);
        var config = getResources().getConfiguration();
        if (config.screenWidthDp / config.fontScale < 330) {
            int inset = getResources().getDimensionPixelSize(R.dimen.gap) / 2;
            ui.settle.setPaddingRelative(inset, 0, inset, 0);
            ui.total.setTextSize(14);
        }
        ui.all.setOnClickListener(v -> {
            if (busy) return;
            boolean target = ui.all.isChecked();
            Queue<CartLine> changes = new ArrayDeque<>();
            for (CartLine line : lines) {
                if (line.available() && line.checked != target) changes.add(line);
            }
            setBusy(true);
            selectNext(changes, target);
        });
        ui.settle.setOnClickListener(v -> {
            if (busy) return;
            long[] ids = lines.stream().filter(l -> l.checked && l.available()).mapToLong(l -> l.id).toArray();
            if (ids.length > 0) startActivity(new Intent(requireContext(), CheckoutActivity.class)
                    .putExtra("cartItemIds", ids));
        });
    }

    @Override public void onResume() {
        super.onResume();
        if (!busy) load();
    }

    private Call<?> suggestions;

    private void load() {
        if (suggestions != null) suggestions.cancel();
        ui.suggestionTitle.setVisibility(View.GONE);
        ui.emptyScroll.setVisibility(View.GONE);
        ui.suggestions.removeAllViews();
        ui.end.setVisibility(View.GONE);
        ui.products.setVisibility(View.VISIBLE);
        lines.clear();
        setBusy(true);
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setCompoundDrawables(null, null, null, null);
        Feedback.status(ui.status, "正在加载购物车…", false);
        ui.retry.setVisibility(View.GONE);
        var call = API.cart();
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<CartLine> data) {
                lines.addAll(data);
                setBusy(false);
                ui.status.setVisibility(View.GONE);
                if (lines.isEmpty()) {
                    ui.products.setVisibility(View.GONE);
                    ui.emptyScroll.setVisibility(View.VISIBLE);
                    ui.emptyScroll.scrollTo(0, 0);
                    var current = ui;
                    suggestions = com.example.mall.ui.shared.Suggestions.rows(ui.suggestionTitle,
                            ui.suggestions, ui.end, "cartPicks", () -> {
                                if (ui == current && !busy) load();
                            });
                }
            }

            @Override public void failure(String message) {
                busy = false;
                Feedback.status(ui.status, getString(R.string.failed).equals(message)
                        ? "购物车暂时无法同步，联网后请重新加载" : message, true);
                ui.retry.setText(R.string.retry);
                ui.retry.setVisibility(View.VISIBLE);
                ui.retry.setOnClickListener(v -> load());
            }
        });
    }

    private void setBusy(boolean value) {
        busy = value;
        long count = 0;
        int eligible = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (CartLine l : lines) {
            if (!l.available()) continue;
            eligible++;
            if (l.checked) {
                count += l.quantity;
                total = total.add(l.price.multiply(BigDecimal.valueOf(l.quantity)));
            }
        }
        ui.bar.setVisibility(lines.isEmpty() ? View.GONE : View.VISIBLE);
        ui.all.setChecked(eligible > 0 && lines.stream().filter(CartLine::available).allMatch(l -> l.checked));
        ui.all.setEnabled(!busy && eligible > 0);
        PriceFormatter.setTotal(ui.total, total);
        ui.settle.setText(getString(R.string.cart_count, count));
        ui.settle.setEnabled(!busy && count > 0);
        adapter.setBusy(value);
    }

    private void selectNext(Queue<CartLine> queue, boolean target) {
        CartLine line = queue.poll();
        if (line == null) {
            setBusy(false);
            return;
        }
        change(line, null, target, () -> selectNext(queue, target));
    }

    private void change(CartLine line, Integer quantity, Boolean checked, Runnable done) {
        CartChange input = new CartChange();
        input.quantity = quantity;
        input.checked = checked;
        var call = API.update(line.id, input);
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(CartLine updated) {
                lines.set(lines.indexOf(line), updated);
                done.run();
            }
            @Override public void failure(String message) { refreshAfterFailure(message); }
        });
    }

    @Override public void edit(CartLine line, Integer quantity, Boolean checked) {
        if (busy) return;
        setBusy(true);
        change(line, quantity, checked, () -> setBusy(false));
    }

    private void refreshAfterFailure(String message) {
        Feedback.error(ui.getRoot(), message);
        load();
    }

    @Override public void remove(CartLine line) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle("移出购物车？").setMessage(line.name)
                .setNegativeButton("取消", null).setPositiveButton(R.string.remove, (dialog, which) -> {
                    if (ui == null || busy) return;
                    setBusy(true);
                    var call = API.remove(line.id);
                    pending = call;
                    call.enqueue(new ApiCallback.Empty() {
                        @Override public void success(Void ignored) { load(); }
                        @Override public void failure(String message) { refreshAfterFailure(message); }
                    });
                }).show();
    }

    @Override public void onDestroyView() {
        if (pending != null) pending.cancel();
        if (suggestions != null) suggestions.cancel();
        ui.products.setAdapter(null);
        busy = false;
        ui = null;
        super.onDestroyView();
    }
}
