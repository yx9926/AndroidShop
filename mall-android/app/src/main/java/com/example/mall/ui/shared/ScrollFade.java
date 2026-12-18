package com.example.mall.ui.shared;

import android.view.View;
import com.example.mall.R;

public final class ScrollFade {
    private ScrollFade() {}

    static void enable(View view) {
        view.setFadingEdgeLength(view.getResources().getDimensionPixelSize(R.dimen.scroll_fade));
        view.setVerticalFadingEdgeEnabled(true);
    }

    public static void header(View header, int scrolled) {
        float fraction = Math.min(1f, Math.max(0, scrolled) / (float) Math.max(1, header.getHeight()));
        header.setAlpha(1f - fraction * fraction);
    }
}
