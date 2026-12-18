package com.example.mall.ui.shared;

import android.widget.*;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;

final class RegionPicker {
    private final JSONObject areas;
    private final EditText field;
    private final ListView choices;

    static void attach(LinearLayout layout, EditText field) {
        try (var stream = layout.getContext().getAssets().open("regions.json");
             var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
            StringBuilder json = new StringBuilder();
            char[] buffer = new char[4096];
            int length;
            while ((length = reader.read(buffer)) != -1) json.append(buffer, 0, length);
            new RegionPicker(layout, field, new JSONObject(json.toString()));
        } catch (java.io.IOException | org.json.JSONException ignored) {
            // The province and district can still be entered manually.
        }
    }

    private RegionPicker(LinearLayout layout, EditText field, JSONObject areas) {
        this.areas = areas;
        this.field = field;
        var context = field.getContext();
        var reset = new TextView(context);
        reset.setText("重新选择省份");
        reset.setTextColor(context.getColor(com.example.mall.R.color.brand));
        int pad = Math.round(12 * context.getResources().getDisplayMetrics().density);
        reset.setPadding(0, pad, 0, pad);
        reset.setOnClickListener(v -> { field.setText(""); show("86", ""); });
        layout.addView(reset);
        choices = new ListView(context);
        layout.addView(choices, -1, Math.min(22 * pad, context.getResources().getDisplayMetrics().heightPixels / 3));
        show("86", "");
    }

    private void show(String parent, String prefix) {
        JSONObject children = areas.optJSONObject(parent);
        if (children == null || children.length() == 0) {
            choices.setVisibility(android.view.View.GONE);
            return;
        }
        var codes = new ArrayList<String>();
        children.keys().forEachRemaining(codes::add);
        Collections.sort(codes);
        var labels = new ArrayList<String>();
        for (String code : codes) labels.add(children.optString(code));
        choices.setVisibility(android.view.View.VISIBLE);
        choices.setAdapter(new ArrayAdapter<>(field.getContext(), android.R.layout.simple_list_item_1, labels));
        choices.setOnItemClickListener((list, view, index, id) -> {
            String name = labels.get(index);
            String address = name.equals("市辖区") || name.equals("县") ? prefix : (prefix + " " + name).trim();
            field.setText(address);
            show(codes.get(index), address);
        });
    }
}
