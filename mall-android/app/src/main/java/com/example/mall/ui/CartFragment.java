package com.example.mall.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.*;
import com.example.mall.R;
import com.example.mall.databinding.*;
import com.example.mall.model.ShopModels.*;
import com.example.mall.network.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.math.BigDecimal;
import java.util.*;
import retrofit2.Call;
import static com.example.mall.network.RetrofitClient.API;

public class CartFragment extends Fragment {
    private FragmentListBinding ui;
    private final List<Line> lines = new ArrayList<>();
    private final CartAdapter adapter = new CartAdapter();
    private Call<?> pending;
    private boolean busy;

    public CartFragment() { super(R.layout.fragment_list); }

    @Override public void onViewCreated(View view, Bundle state) {
        ui = FragmentListBinding.bind(view);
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
            Queue<Line> changes = new ArrayDeque<>();
            for (Line line : lines) {
                if (available(line) && line.checked != target) changes.add(line);
            }
            setBusy(true);
            selectNext(changes, target);
        });
        ui.settle.setOnClickListener(v -> {
            if (busy) return;
            long[] ids = lines.stream().filter(l -> l.checked && available(l)).mapToLong(l -> l.id).toArray();
            if (ids.length > 0) startActivity(new Intent(requireContext(), CheckoutActivity.class)
                    .putExtra("cartItemIds", ids));
        });
    }

    @Override public void onResume() {
        super.onResume();
        if (!busy) load();
    }

    private void load() {
        lines.clear();
        setBusy(true);
        ui.status.setVisibility(View.VISIBLE);
        ui.status.setCompoundDrawables(null, null, null, null);
        ui.status.setText(R.string.loading);
        ui.retry.setVisibility(View.GONE);
        var call = API.cart();
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Line> data) {
                lines.addAll(data);
                setBusy(false);
                ui.status.setVisibility(lines.isEmpty() ? View.VISIBLE : View.GONE);
                if (lines.isEmpty()) {
                    ui.status.setCompoundDrawablesWithIntrinsicBounds(0, R.drawable.ic_package, 0, 0);
                    ui.status.setText(R.string.cart_empty);
                    ui.retry.setText(R.string.shopping);
                    ui.retry.setVisibility(View.VISIBLE);
                    ui.retry.setOnClickListener(v -> ((MainActivity) requireActivity()).showHome());
                }
            }

            @Override public void failure(String message) {
                busy = false;
                ui.status.setText(message);
                ui.retry.setText(R.string.retry);
                ui.retry.setVisibility(View.VISIBLE);
                ui.retry.setOnClickListener(v -> load());
            }
        });
    }

    static boolean available(Line l) {
        return l.published && l.stock >= l.quantity && l.quantity > 0;
    }

    private void setBusy(boolean value) {
        busy = value;
        long count = 0;
        int eligible = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (Line l : lines) {
            if (!available(l)) continue;
            eligible++;
            if (l.checked) {
                count += l.quantity;
                total = total.add(l.price.multiply(BigDecimal.valueOf(l.quantity)));
            }
        }
        ui.bar.setVisibility(lines.isEmpty() ? View.GONE : View.VISIBLE);
        ui.all.setChecked(eligible > 0 && lines.stream().filter(CartFragment::available).allMatch(l -> l.checked));
        ui.all.setEnabled(!busy && eligible > 0);
        ui.total.setText(getString(R.string.total, total));
        ui.settle.setText(getString(R.string.cart_count, count));
        ui.settle.setEnabled(!busy && count > 0);
        adapter.notifyDataSetChanged();
    }

    private void selectNext(Queue<Line> queue, boolean target) {
        Line line = queue.poll();
        if (line == null) {
            setBusy(false);
            return;
        }
        change(line, null, target, () -> selectNext(queue, target));
    }

    private void change(Line line, Integer quantity, Boolean checked, Runnable done) {
        CartChange input = new CartChange();
        input.quantity = quantity;
        input.checked = checked;
        var call = API.update(line.id, input);
        pending = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(Line updated) {
                lines.set(lines.indexOf(line), updated);
                done.run();
            }
            @Override public void failure(String message) { refreshAfterFailure(message); }
        });
    }

    private void edit(Line line, Integer quantity, Boolean checked) {
        if (busy) return;
        setBusy(true);
        change(line, quantity, checked, () -> setBusy(false));
    }

    private void refreshAfterFailure(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        load();
    }

    private void remove(Line line) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle("移出购物车？").setMessage(line.name)
                .setNegativeButton("取消", null).setPositiveButton(R.string.remove, (dialog, which) -> {
                    if (ui == null || busy) return;
                    setBusy(true);
                    var call = API.remove(line.id);
                    pending = call;
                    call.enqueue(new ApiCallback<>() {
                        @Override public void success(Void ignored) { load(); }
                        @Override public void failure(String message) { refreshAfterFailure(message); }
                    });
                }).show();
    }

    private static class Holder extends RecyclerView.ViewHolder {
        final ItemCartBinding row;
        Holder(ItemCartBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    private class CartAdapter extends RecyclerView.Adapter<Holder> {
        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            return new Holder(ItemCartBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            var row = holder.row;
            Line l = lines.get(position);
            row.name.setText(l.name);
            row.price.setText(getString(R.string.price, l.price));
            row.stock.setTextColor(requireContext().getColor(available(l) ? R.color.secondary : R.color.error));
            row.stock.setText(!l.published ? "已下架" : available(l) ? "库存 " + l.stock : "库存不足 · 剩余 " + l.stock);
            row.quantity.setText(String.valueOf(l.quantity));
            ProductActions.cover(row.icon, l.cover);
            row.checked.setContentDescription(l.name);
            row.checked.setEnabled(!busy && available(l));
            row.checked.setChecked(available(l) && l.checked);
            row.checked.setOnClickListener(v -> edit(l, null, row.checked.isChecked()));
            row.minus.setEnabled(!busy && l.published && l.stock > 0 && l.quantity > 1);
            row.minus.setOnClickListener(v -> edit(l, Math.min(l.quantity - 1, l.stock), null));
            row.plus.setEnabled(!busy && l.published && l.quantity < l.stock);
            row.plus.setOnClickListener(v -> edit(l, l.quantity + 1, null));
            row.remove.setEnabled(!busy);
            row.remove.setOnClickListener(v -> remove(l));
        }

        @Override public int getItemCount() { return lines.size(); }
    }

    @Override public void onDestroyView() {
        if (pending != null) pending.cancel();
        ui.products.setAdapter(null);
        busy = false;
        ui = null;
        super.onDestroyView();
    }
}
