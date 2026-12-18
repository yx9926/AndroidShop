package com.example.mall.ui.shared;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

public final class SquareFrame extends FrameLayout {
    public SquareFrame(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int width, int height) {
        super.onMeasure(width, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(width), MeasureSpec.EXACTLY));
    }
}
