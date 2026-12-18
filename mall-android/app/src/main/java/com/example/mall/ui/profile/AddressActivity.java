package com.example.mall.ui.profile;

import android.os.Bundle;
import android.widget.Toast;
import com.example.mall.databinding.*;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.shared.AddressForm;

public class AddressActivity extends ShoppingScreen {
    private String editing;
    private String owner;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        owner = state == null ? AddressForm.accountKey() : state.getString("owner");
        if (!AddressForm.accountKey().equals(owner)) {
            finish();
            return;
        }
        var ui = ActivityAddressBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        ui.toolbar.setNavigationOnClickListener(v -> finish());
        AddressForm.setup(ui, state != null);
        editing = state == null ? null : state.getString("editing");
        var entries = AddressForm.book(this);
        if (AddressForm.hasBackup(this)) {
            ui.toolbar.getMenu().add("管理地址备份").setOnMenuItemClickListener(item -> {
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("地址备份")
                        .setMessage("恢复可读取的地址，当前同编号地址会保留。清除备份不会删除当前地址。")
                        .setPositiveButton("恢复", (dialog, which) -> {
                            int count = AddressForm.restoreBackup(this, owner, entries);
                            if (count < 0) {
                                finish();
                                return;
                            }
                            Toast.makeText(this, count == 0 ? "没有可恢复的新地址" : "已恢复 " + count + " 条地址",
                                    Toast.LENGTH_SHORT).show();
                        }).setNeutralButton("清除备份", (dialog, which) -> {
                            if (!AddressForm.discardBackup(this, owner)) finish();
                            item.setVisible(false);
                        }).setNegativeButton("取消", null).show();
                return true;
            });
        }
        ui.toolbar.getMenu().add("地址簿").setOnMenuItemClickListener(item -> {
            var labels = new java.util.ArrayList<String>();
            labels.add("＋ 新增地址");
            for (var entry : entries) labels.add(entry.summary());
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("管理收货地址")
                    .setItems(labels.toArray(new String[0]), (dialog, index) -> {
                        if (index == 0) {
                            editing = null;
                            AddressForm.populate(ui, null);
                            return;
                        }
                        var entry = entries.get(index - 1);
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle(entry.summary())
                                .setItems(new String[]{"编辑地址", "设为默认", "删除地址"}, (d, action) -> {
                                    if (action == 0) {
                                        editing = entry.id;
                                        AddressForm.populate(ui, entry);
                                    } else if (action == 1) {
                                        entries.forEach(e -> e.primary = e == entry);
                                        AddressForm.store(this, entries);
                                        finish();
                                    } else {
                                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                                                .setTitle("确认删除地址？").setMessage(entry.summary())
                                                .setNegativeButton("取消", null).setPositiveButton("删除", (confirm, w) -> {
                                                    entries.remove(entry);
                                                    AddressForm.store(this, entries);
                                                    finish();
                                                }).show();
                                    }
                                }).show();
                    }).show();
            return true;
        }).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        if (state == null && !entries.isEmpty()) {
            var first = entries.stream().filter(e -> e.primary).findFirst().orElse(entries.get(0));
            editing = first.id;
            AddressForm.populate(ui, first);
        }
        ui.save.setOnClickListener(v -> {
            CheckoutRequest data = new CheckoutRequest();
            if (!AddressForm.read(ui.shipping, data)) return;
            if (data.address.length() + ui.shipping.region.length() + (ui.shipping.region.length() == 0 ? 0 : 1) > 255) {
                ui.shipping.address.setError("所在地区和详细地址合计不能超过255个字符");
                return;
            }
            AddressForm.save(this, data, ui, editing);
            Toast.makeText(this, "地址已保存", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (!AddressForm.accountKey().equals(owner)) finish();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("owner", owner);
        state.putString("editing", editing);
        super.onSaveInstanceState(state);
    }
}
