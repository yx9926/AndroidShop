package com.example.mall.ui.shared;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;

/** Keep the end caption outside adapter positions, including on uneven two-column grids. */
public final class MallList extends RecyclerView {
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String caption;

    public MallList(Context context, AttributeSet attrs) {
        super(context, attrs);
        ScrollFade.enable(this);
        var metrics = getResources().getDisplayMetrics();
        caption = getResources().getString(R.string.list_end);
        text.setColor(context.getColor(R.color.hint));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, 12, metrics));
        int space = Math.round(32 * metrics.density + text.getFontSpacing());
        setClipToPadding(false);
        setPadding(getPaddingLeft(), getPaddingTop(), getPaddingRight(), space);
        addItemDecoration(new ItemDecoration() {
            @Override public void onDrawOver(Canvas canvas, RecyclerView list, State state) {
                int count = state.getItemCount();
                if (count == 0 || state.isPreLayout() || list.getLayoutManager() == null
                        || list.getLayoutManager().findViewByPosition(count - 1) == null) return;
                int bottom = 0;
                for (int i = 0; i < list.getChildCount(); i++) {
                    int edge = list.getLayoutManager().getDecoratedBottom(list.getChildAt(i));
                    bottom = Math.max(bottom, edge);
                }
                canvas.drawText(caption, list.getWidth() / 2f,
                        bottom + (space - text.ascent() - text.descent()) / 2f, text);
            }
        });
    }

    @Override protected float getBottomFadingEdgeStrength() { return 0f; }

    @Override public void onScrolled(int dx, int dy) {
        super.onScrolled(dx, dy);
        var first = findViewHolderForAdapterPosition(0);
        if (first != null && first.itemView.getId() == R.id.carouselHeader) {
            ScrollFade.header(first.itemView, -first.itemView.getTop());
        }
    }
}
