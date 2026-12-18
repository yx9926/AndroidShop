package com.example.mall.ui.shared;

import android.graphics.Color;
import android.view.View;
import android.widget.TextView;
import com.example.mall.R;
import com.google.android.material.snackbar.Snackbar;

public final class Feedback {
    private Feedback() {}

    public static void status(TextView view, CharSequence text, boolean warning) {
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        view.setTextColor(view.getContext().getColor(warning ? R.color.alert_text : R.color.secondary));
        view.setBackgroundResource(warning ? R.drawable.bg_notice_error : 0);
        int pad = Math.round(10 * view.getResources().getDisplayMetrics().density);
        view.setPadding(pad, pad, pad, pad);
        view.setText(text);
    }

    public static void error(View source, String text) {
        if (!source.isAttachedToWindow()) return;
        View root = source.getRootView();
        View anchor = root.findViewById(R.id.navigation);
        if (anchor == null) anchor = root.findViewById(R.id.bottomActions);
        Snackbar bar = Snackbar.make(source, text, Snackbar.LENGTH_LONG)
                .setBackgroundTint(0xFFD81136).setTextColor(Color.WHITE).setTextMaxLines(4);
        if (anchor != null && anchor.isShown()) bar.setAnchorView(anchor);
        bar.show();
    }
}
