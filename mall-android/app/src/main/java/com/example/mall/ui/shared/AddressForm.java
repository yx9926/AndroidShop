package com.example.mall.ui.shared;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.mall.R;
import com.example.mall.databinding.FormAddressBinding;
import com.example.mall.model.CheckoutRequest;
import com.example.mall.network.ApiConfig;
import static com.example.mall.network.RetrofitClient.session;

public final class AddressForm {
    private static SharedPreferences addresses(Context context) {
        return context.getSharedPreferences("shipping", Context.MODE_PRIVATE);
    }

    public static String accountKey() {
        return ApiConfig.BASE_URL + "#" + session.userId() + "#" + session.username() + "#";
    }

    public static class Entry {
        public String id, receiver, phone, address, region;
        public boolean primary;
        public int label;
        public String summary() {
            String tag = label == 1 ? "公司" : label == 2 ? "学校" : "家";
            return (primary ? "默认 · " : "") + tag + "  " + receiver + "  " + phone + "\n" + address;
        }
    }

    public static synchronized java.util.List<Entry> book(Context context) {
        return book(addresses(context), accountKey());
    }

    private static java.util.List<Entry> book(SharedPreferences prefs, String k) {
        try {
            return readBook(prefs, k);
        } catch (com.google.gson.JsonParseException | ClassCastException ex) {
            backup(prefs, k);
            android.util.Log.w("AddressForm", "地址数据损坏，已跳过读取");
            return new java.util.ArrayList<>();
        }
    }

    private static void backup(SharedPreferences prefs, String k) {
        var snapshot = prefs.getAll();
        var values = new java.util.TreeMap<String, Object>();
        for (String field : new String[]{"book","receiver","phone","address","default","label","region"})
            if (snapshot.containsKey(k + field)) values.put(field, snapshot.get(k + field));
        values.put("version", 1);
        String raw = new com.google.gson.Gson().toJson(values);
        if (fingerprint(raw).equals(prefs.getString(k + "dismissedBackup", null))) return;
        prefs.edit().putString(k + "bookBackup", raw).remove(k + "dismissedBackup").apply();
    }

    private static String fingerprint(String raw) {
        return okio.ByteString.encodeUtf8(raw).sha256().hex();
    }

    public static boolean hasBackup(Context context) {
        return addresses(context).contains(accountKey() + "bookBackup");
    }

    public static synchronized boolean discardBackup(Context context, String key) {
        if (!accountKey().equals(key)) return false;
        var prefs = addresses(context);
        String raw = prefs.getString(key + "bookBackup", null);
        if (raw != null) prefs.edit().putString(key + "dismissedBackup", fingerprint(raw))
                .remove(key + "bookBackup").apply();
        return true;
    }

    // 逐条读取，保留当前地址簿中同 ID 的新内容。
    public static synchronized int restoreBackup(Context context, String key, java.util.List<Entry> current) {
        if (!accountKey().equals(key)) return -1;
        var prefs = addresses(context);
        current.clear();
        current.addAll(book(prefs, key));
        var gson = new com.google.gson.Gson();
        var recovered = new java.util.ArrayList<Entry>();
        try {
            var snapshot = com.google.gson.JsonParser.parseString(
                    prefs.getString(key + "bookBackup", "{}")).getAsJsonObject();
            if (snapshot.has("version") && !"1".equals(snapshot.get("version").getAsString())) return 0;
            if (!snapshot.has("book") || !snapshot.get("book").isJsonPrimitive()) return 0;
            var rows = com.google.gson.JsonParser.parseString(snapshot.get("book").getAsString()).getAsJsonArray();
            var ids = new java.util.HashSet<String>();
            for (Entry entry : current) ids.add(entry.id);
            for (var row : rows) {
                if (!row.isJsonObject()) continue;
                try {
                    var entry = gson.fromJson(row, Entry.class);
                    if (entry.id == null || entry.receiver == null || entry.phone == null
                            || entry.address == null || !ids.add(entry.id)) continue;
                    if (entry.region == null) entry.region = "";
                    entry.primary = current.isEmpty() && recovered.isEmpty();
                    recovered.add(entry);
                } catch (com.google.gson.JsonParseException ex) {
                    android.util.Log.w("AddressForm", "跳过无法恢复的地址项");
                }
            }
        } catch (com.google.gson.JsonParseException | IllegalStateException | ClassCastException
                 | UnsupportedOperationException ex) {
            android.util.Log.w("AddressForm", "无法读取备份");
            return 0;
        }
        if (!recovered.isEmpty()) {
            if (!accountKey().equals(key)) return -1;
            current.addAll(recovered);
            store(context, key, current);
        }
        return recovered.size();
    }

    private static java.util.List<Entry> readBook(SharedPreferences prefs, String k) {
        String raw = prefs.getString(k + "book", null);
        var entries = new java.util.ArrayList<Entry>();
        if (raw != null) {
            Entry[] rows = new com.google.gson.Gson().fromJson(raw, Entry[].class);
            if (rows != null) for (Entry row : rows) {
                if (row == null || row.id == null || row.receiver == null || row.phone == null
                        || row.address == null) continue;
                if (row.region == null) row.region = "";
                entries.add(row);
            }
            if (rows == null || rows.length != entries.size()) backup(prefs, k);
            return entries;
        }
        if (prefs.contains(k + "address")) {
            Entry old = new Entry();
            old.id = "legacy";
            old.receiver = prefs.getString(k + "receiver", "");
            old.phone = prefs.getString(k + "phone", "");
            old.address = prefs.getString(k + "address", "");
            old.region = prefs.getString(k + "region", "");
            old.label = prefs.getInt(k + "label", 0);
            old.primary = prefs.getBoolean(k + "default", true);
            entries.add(old);
            // 首次迁移保留旧字段，后续显式保存才清理。
            prefs.edit().putString(k + "book", new com.google.gson.Gson().toJson(entries))
                    .putInt(k + "bookVersion", 1).apply();
        }
        return entries;
    }

    public static synchronized void store(Context context, java.util.List<Entry> entries) {
        store(context, accountKey(), entries);
    }

    private static void store(Context context, String key, java.util.List<Entry> entries) {
        var edit = addresses(context).edit().remove(key + "dismissedBackup").putInt(key + "bookVersion", 1).putString(key + "book", new com.google.gson.Gson().toJson(entries));
        for (String field : new String[]{"receiver","phone","address","default","label","region"}) edit.remove(key + field);
        edit.apply();
    }

    private static Entry primary(Context context) {
        return book(context).stream().filter(e -> e.primary).findFirst().orElse(null);
    }

    public static String destination(Context context) {
        var e = primary(context);
        return e == null ? "请设置收货地址" : e.address;
    }

    private static void copy(FormAddressBinding form, Entry e) {
        form.receiver.setText(e.receiver);
        form.phone.setText(e.phone);
        form.address.setText(e.address);
    }

    public static void choose(Context context, FormAddressBinding form) {
        var entries = book(context);
        if (entries.isEmpty()) {
            android.widget.Toast.makeText(context, "暂无保存的地址，可直接填写下方表单", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(context).setTitle("选择收货地址")
                .setItems(entries.stream().map(Entry::summary).toArray(String[]::new),
                        (dialog, index) -> copy(form, entries.get(index))).show();
    }

    public static void fill(FormAddressBinding form, boolean checkout) {
        form.regionRow.setVisibility(checkout ? android.view.View.GONE : android.view.View.VISIBLE);
        var e = primary(form.getRoot().getContext());
        if (e != null) copy(form, e);
        form.hint.setText(e == null ? "请填写本次收货信息" : "本次修改仅用于当前订单");
    }

    public static boolean read(FormAddressBinding form, CheckoutRequest data) {
        data.receiver = form.receiver.getText().toString().trim();
        data.phone = form.phone.getText().toString().trim();
        data.address = form.address.getText().toString().trim();
        if (data.receiver.isEmpty()) {
            form.receiver.setError("请填写收货人");
            form.receiver.requestFocus();
        } else if (!data.phone.matches("[+]?[0-9][0-9 -]{5,22}[0-9]")) {
            form.phone.setError("请填写正确的联系电话");
            form.phone.requestFocus();
        } else if (data.address.isEmpty()) {
            form.address.setError("请填写收货地址");
            form.address.requestFocus();
        } else return true;
        return false;
    }

    public static void setup(com.example.mall.databinding.ActivityAddressBinding ui, boolean restore) {
        Context context = ui.getRoot().getContext();
        if (!restore) populate(ui, null);
        ui.shipping.hint.setVisibility(android.view.View.GONE);
        ui.shipping.region.setFreezesText(true);
        ui.shipping.region.setOnClickListener(v -> {
            var dialog = new com.google.android.material.bottomsheet.BottomSheetDialog(context);
            var layout = new android.widget.LinearLayout(context);
            layout.setOrientation(android.widget.LinearLayout.VERTICAL);
            int pad = Math.round(context.getResources().getDisplayMetrics().density * 20);
            layout.setPadding(pad, pad, pad, pad);
            var field = new android.widget.EditText(context);
            field.setHint("请选择或手动输入省市区");
            field.setSingleLine();
            String current = ui.shipping.region.getText().toString();
            field.setText(current);
            layout.addView(field);
            RegionPicker.attach(layout, field);
            var confirm = new com.google.android.material.button.MaterialButton(context);
            confirm.setText("确定");
            confirm.setOnClickListener(t -> {
                String value = field.getText().toString().trim();
                ui.shipping.region.setText(value);
                dialog.dismiss();
            });
            layout.addView(confirm);
            dialog.setContentView(layout);
            dialog.show();
        });
    }

    public static void populate(com.example.mall.databinding.ActivityAddressBinding ui, Entry entry) {
        Entry e = entry == null ? new Entry() : entry;
        ui.isDefault.setChecked(entry == null ? primary(ui.getRoot().getContext()) == null : e.primary);
        ui.labels.check(ui.labels.getChildAt(Math.max(0, Math.min(e.label, 2))).getId());
        ui.shipping.region.setText(e.region);
        copy(ui.shipping, e);
        if (e.region != null && e.address != null && e.address.startsWith(e.region))
            ui.shipping.address.setText(e.address.substring(e.region.length()).trim());
    }

    public static void save(Context context, CheckoutRequest data, com.example.mall.databinding.ActivityAddressBinding ui, String id) {
        var entries = book(context);
        Entry e = new Entry();
        e.id = id == null ? java.util.UUID.randomUUID().toString() : id;
        e.region = ui.shipping.region.getText().toString();
        e.address = e.region.isEmpty() ? data.address : e.region + " " + data.address;
        e.receiver = data.receiver;
        e.phone = data.phone;
        e.label = ui.labels.indexOfChild(ui.labels.findViewById(ui.labels.getCheckedChipId()));
        e.primary = ui.isDefault.isChecked();
        entries.removeIf(item -> e.id.equals(item.id));
        if (e.primary) entries.forEach(item -> item.primary = false);
        entries.add(0, e);
        store(context, entries);
    }
}
