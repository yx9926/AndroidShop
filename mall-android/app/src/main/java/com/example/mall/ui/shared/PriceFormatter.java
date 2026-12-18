package com.example.mall.ui.shared;

import android.graphics.Paint;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.widget.TextView;
import com.example.mall.R;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Keeps price hierarchy consistent across product, cart and order surfaces. */
public final class PriceFormatter {
    private PriceFormatter() {}

    public static void setPrice(TextView view, BigDecimal value) {
        setPrice(view, value, 20);
    }

    public static void setPrice(TextView view, BigDecimal value, int size) {
        view.setText(value == null ? "" : format(view, value, size));
    }

    public static void setOriginal(TextView view, BigDecimal value) {
        if (value == null) {
            view.setText("");
            return;
        }
        view.setText("¥" + value.setScale(2, RoundingMode.HALF_UP).toPlainString());
        view.setTextColor(view.getContext().getColor(R.color.hint));
        view.setTextSize(12);
        view.setPaintFlags(view.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    }

    public static void setTotal(TextView view, BigDecimal value) {
        if (value == null) {
            view.setText("");
            return;
        }
        SpannableString price = format(view, value, 20);
        SpannableString result = new SpannableString(android.text.TextUtils.concat("合计  ", price));
        result.setSpan(new ForegroundColorSpan(view.getContext().getColor(R.color.secondary)), 0, 4,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(sp(view, 13), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(result);
    }

    private static AbsoluteSizeSpan sp(TextView view, int size) {
        return new AbsoluteSizeSpan(Math.round(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, size, view.getResources().getDisplayMetrics())));
    }

    private static SpannableString format(TextView view, BigDecimal value, int size) {
        String number = value.setScale(2, RoundingMode.HALF_UP).toPlainString();
        int dot = number.indexOf('.');
        if (dot < 0) dot = number.length();
        String text = "¥" + number;
        SpannableString result = new SpannableString(text);
        int orange = view.getContext().getColor(R.color.price);
        result.setSpan(new ForegroundColorSpan(orange), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(sp(view, 13), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        result.setSpan(sp(view, size), 1, dot + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (dot < number.length()) {
            result.setSpan(sp(view, 13), dot + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return result;
    }
}
