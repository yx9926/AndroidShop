package com.example.mall.ui.shared;

import android.content.Context;
import android.util.AttributeSet;
import androidx.core.widget.NestedScrollView;

public final class FadeNestedScrollView extends NestedScrollView {
    public FadeNestedScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
        ScrollFade.enable(this);
    }

    @Override protected float getBottomFadingEdgeStrength() { return 0f; }
}
