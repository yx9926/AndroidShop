package com.example.mall.ui.shared;

import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.Toast;
import androidx.core.widget.NestedScrollView;
import com.example.mall.R;

/** Observe the gesture without intercepting scrolling or SwipeRefreshLayout. */
public final class EdgePull {
    private View target;
    private float startX, startY;
    private int direction;
    private boolean shown;

    private final Runnable hint = () -> {
        if (target != null && target.isShown() && target.hasWindowFocus()
                && !target.canScrollVertically(direction)) {
            Toast.makeText(target.getContext(), R.string.pull_limit, Toast.LENGTH_SHORT).show();
            shown = true;
        }
    };

    public void cancel() {
        if (target != null) target.removeCallbacks(hint);
        target = null;
        direction = 0;
    }

    public void observe(View root, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                cancel();
                shown = false;
                startX = event.getRawX();
                startY = event.getRawY();
                target = find(root, (int) startX, (int) startY, new Rect());
            }
            case MotionEvent.ACTION_MOVE -> {
                if (target == null || shown) return;
                float dy = event.getRawY() - startY;
                int edge = dy > 0 ? -1 : 1;
                if (target.canScrollVertically(edge)) {
                    startY = event.getRawY();
                    edge = 0;
                }
                if (Math.abs(dy) < 64 * root.getResources().getDisplayMetrics().density
                        || Math.abs(dy) < Math.abs(event.getRawX() - startX)) edge = 0;
                if (edge != direction) {
                    target.removeCallbacks(hint);
                    direction = edge;
                    if (edge != 0) target.postDelayed(hint, 800);
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancel();
        }
    }

    private View find(View view, int x, int y, Rect bounds) {
        if (!view.isShown() || !view.getGlobalVisibleRect(bounds) || !bounds.contains(x, y)) return null;
        if (view instanceof MallList list)
            return list.getAdapter() != null && list.getAdapter().getItemCount() > 0 ? list : null;
        if (view instanceof NestedScrollView || view instanceof ScrollView && view.getId() == R.id.profileScroll)
            return view;
        if (view instanceof ViewGroup group) {
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View hit = find(group.getChildAt(i), x, y, bounds);
                if (hit != null) return hit;
            }
        }
        return null;
    }
}
