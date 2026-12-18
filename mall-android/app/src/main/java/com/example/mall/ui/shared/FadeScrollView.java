package com.example.mall.ui.shared;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

public final class FadeScrollView extends ScrollView {
    public FadeScrollView(Context context, AttributeSet attrs) {
        super(context, attrs);
        ScrollFade.enable(this);
    }

    @Override protected float getBottomFadingEdgeStrength() { return 0f; }
}
