package com.example.mall.adapter;

import android.graphics.drawable.GradientDrawable;
import com.example.mall.R;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.example.mall.databinding.ItemCarouselBinding;
import com.example.mall.databinding.ItemFeatureBinding;
import com.example.mall.model.Product;
import com.example.mall.ui.catalog.ProductDetailActivity;
import com.example.mall.ui.shared.ProductActions;
import java.util.List;

final class FeatureCarousel extends RecyclerView.ViewHolder implements Runnable {
    private static final int[][] COLORS = {
        {R.color.carousel_tone_0, R.color.carousel_tone_1}, {R.color.carousel_tone_2, R.color.carousel_tone_3},
        {R.color.carousel_tone_4, R.color.carousel_tone_5}, {R.color.carousel_tone_6, R.color.carousel_tone_7}
    };
    private final ItemCarouselBinding ui;
    private int count;
    private Runnable exposure;
    private final android.graphics.Rect visible = new android.graphics.Rect();
    private final android.view.ViewTreeObserver.OnPreDrawListener beforeDraw = () -> {
        if (exposure != null && itemView.hasWindowFocus() && itemView.isShown()
                && itemView.getGlobalVisibleRect(visible) && visible.height() * 2 >= itemView.getHeight())
            exposure.run();
        return true;
    };
    private java.util.function.IntConsumer selected;
    private int indicated = -1;

    FeatureCarousel(ItemCarouselBinding binding) {
        super(binding.getRoot());
        ui = binding;
        ui.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                indicators(position);
                if (selected != null) selected.accept(position);
            }
            @Override public void onPageScrollStateChanged(int state) {
                itemView.removeCallbacks(FeatureCarousel.this);
                if (state == ViewPager2.SCROLL_STATE_IDLE) schedule();
            }
        });
        itemView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnPreDrawListener(beforeDraw);
                schedule();
            }
            @Override public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(beforeDraw);
                v.removeCallbacks(FeatureCarousel.this);
            }
        });
    }

    void bind(List<Product> picks, int page, java.util.function.IntConsumer listener, Runnable exposure) {
        this.exposure = exposure;
        selected = listener;
        itemView.removeCallbacks(this);
        count = picks.size();
        ui.pager.setAdapter(new RecyclerView.Adapter<Slide>() {
            @Override public int getItemCount() { return picks.size(); }
            @Override public Slide onCreateViewHolder(ViewGroup parent, int type) {
                return new Slide(ItemFeatureBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            }
            @Override public void onBindViewHolder(Slide slide, int index) {
                Product product = picks.get(index);
                var row = slide.row;
                var context = row.getRoot().getContext();
                int[] tones = COLORS[index % COLORS.length];
                row.getRoot().setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{context.getColor(tones[0]), context.getColor(tones[1])}));
                row.badge.setText(context.getString(R.string.carousel_badge, product.category));
                row.name.setText(product.name);
                row.price.setText(context.getString(R.string.carousel_price, product.price.toPlainString()));
                ProductActions.cover(row.icon, product.cover);
                row.getRoot().setOnClickListener(v -> ProductDetailActivity.open(v.getContext(), product.id));
            }
        });
        ui.pager.setCurrentItem(page, false);
        indicators(page);
        schedule();
    }

    private void indicators(int current) {
        // ViewPager2 首次布局也会回调第 0 页，避免此时移除已测量的指示点。
        if (indicated == current && ui.dots.getChildCount() == count) return;
        indicated = current;
        ui.dots.removeAllViews();
        if (count < 2) return;
        var res = itemView.getResources();
        for (int i = 0; i < count; i++) {
            View dot = new View(itemView.getContext());
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(res.getDimension(R.dimen.carousel_dot_radius));
            shape.setColor(itemView.getContext().getColor(i == current ? R.color.carousel_text : R.color.carousel_dot_idle));
            dot.setBackground(shape);
            var size = new LinearLayout.LayoutParams(res.getDimensionPixelSize(i == current ? R.dimen.carousel_dot_active : R.dimen.carousel_dot_size), res.getDimensionPixelSize(R.dimen.carousel_dot_size));
            size.setMarginEnd(res.getDimensionPixelSize(R.dimen.carousel_dot_gap));
            ui.dots.addView(dot, size);
        }
    }

    private void schedule() {
        itemView.removeCallbacks(this);
        if (count > 1 && itemView.isAttachedToWindow() && android.animation.ValueAnimator.areAnimatorsEnabled())
            itemView.postDelayed(this, itemView.getResources().getInteger(R.integer.carousel_interval_ms));
    }

    @Override public void run() {
        if (itemView.hasWindowFocus() && !itemView.hasFocus() && ui.pager.getScrollState() == ViewPager2.SCROLL_STATE_IDLE)
            ui.pager.setCurrentItem((ui.pager.getCurrentItem() + 1) % count, true);
        schedule();
    }

    private static final class Slide extends RecyclerView.ViewHolder {
        final ItemFeatureBinding row;
        Slide(ItemFeatureBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }
}
