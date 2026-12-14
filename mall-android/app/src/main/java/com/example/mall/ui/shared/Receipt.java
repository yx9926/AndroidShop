package com.example.mall.ui.shared;

import android.view.*;
import com.example.mall.R;
import com.example.mall.databinding.ItemReceiptBinding;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class Receipt {
    public static String time(String value) {
        return LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    public static void add(ViewGroup parent, String name, String cover, BigDecimal price, int quantity) {
        var context = parent.getContext();
        var row = ItemReceiptBinding.inflate(LayoutInflater.from(context), parent, true);
        ProductActions.cover(row.icon, cover);
        row.name.setText(name);
        row.info.setText(context.getString(R.string.order_line, price, quantity));
        row.subtotal.setText(context.getString(R.string.price, price.multiply(BigDecimal.valueOf(quantity))));
    }
}
