package com.example.mall.ui.catalog;

import com.example.mall.ui.shared.ScrollFade;
import android.content.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.example.mall.model.Review;
import com.example.mall.ui.shared.Receipt;
import com.example.mall.ui.shared.AddressForm;
import com.example.mall.ui.shared.Interests;
import com.example.mall.ui.shared.PriceFormatter;
import com.example.mall.ui.main.MainActivity;
import com.example.mall.ui.profile.AddressActivity;
import com.example.mall.databinding.SheetProductBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.example.mall.model.CartLine;
import java.util.List;
import android.os.Bundle;
import com.example.mall.ui.shared.Feedback;
import android.view.View;
import com.example.mall.R;
import com.example.mall.databinding.ActivityProductDetailBinding;
import com.example.mall.db.ProductCache;
import com.example.mall.model.Product;
import com.example.mall.model.Result;
import com.example.mall.network.ApiCallback;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.base.ShoppingScreen;
import com.example.mall.ui.checkout.CheckoutActivity;
import com.example.mall.ui.shared.ProductActions;
import retrofit2.Call;

public class ProductDetailActivity extends ShoppingScreen {
    private ActivityProductDetailBinding ui;
    private long id;
    private Call<Result<Product>> request;

    public static void open(Context context, long id) {
        context.startActivity(new Intent(context, ProductDetailActivity.class).putExtra("productId", id));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = ActivityProductDetailBinding.inflate(getLayoutInflater());
        content(ui.getRoot());
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        id = getIntent().getLongExtra("productId", 0);
        ui.body.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                (view, x, y, oldX, oldY) -> {
                    ScrollFade.header(ui.gallery, y);
                    float alpha = Math.min(1f, y / (float) dp(180));
                    ui.title.setAlpha(alpha);
                    ui.nav.setBackgroundColor(androidx.core.graphics.ColorUtils.setAlphaComponent(
                            getColor(R.color.card), Math.round(255 * alpha)));
                });
        ui.home.setOnClickListener(v -> navigate(false));
        ui.basket.setOnClickListener(v -> navigate(true));
        ui.cartLink.setOnClickListener(v -> navigate(true));
        ui.help.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("购物帮助").setMessage("点击已选可修改数量，点击送至可管理地址。订单可在我的订单中查看。")
                .setPositiveButton("知道了", null).show());
        ui.story.setOnClickListener(v -> tab(false));
        ui.spec.setOnClickListener(v -> tab(true));
        if (state != null) quantity = state.getInt("quantity", 1);
        ui.back.setOnClickListener(v -> finish());
        ui.retry.setOnClickListener(v -> load());
        ui.add.setOnClickListener(v -> ProductActions.add(v, id, quantity, this::refreshCart));
        ui.buy.setOnClickListener(v -> startActivity(new Intent(this, CheckoutActivity.class).putExtra("productId", id).putExtra("quantity", quantity)));
    }

    @Override protected void onResume() {
        super.onResume();
        refreshCart();
        load();
    }

    @Override protected int topInset(int top) {
        ui.nav.setPadding(0, top, 0, 0);
        return 0;
    }

    private void favorite(boolean active) {
        ui.favorite.setVisibility(View.VISIBLE);
        ui.favorite.setText(active ? "♥" : "♡");
        ui.favorite.setTextColor(getColor(active ? R.color.brand : android.R.color.white));
        ui.favorite.setContentDescription(active ? "取消收藏" : "收藏商品");
    }

    private void load() {
        ui.favorite.setVisibility(View.GONE);
        if (request != null) request.cancel();
        ui.body.setVisibility(View.GONE);
        ui.retry.setVisibility(View.GONE);
        ui.status.setVisibility(View.VISIBLE);
        Feedback.status(ui.status, getString(R.string.loading), false);
        ui.add.setTag(null);
        actions(false);
        request = RetrofitClient.API.detail(id);
        var active = request;
        active.enqueue(new ApiCallback<>() {
            @Override public void success(Product data) { showProduct(data, true); }
            @Override public void failure(String message) {
                Feedback.status(ui.status, message, true);
                ui.retry.setVisibility(View.VISIBLE);
            }
            @Override public void disconnected(String reason) {
                ProductCache.get(ProductDetailActivity.this).read(id, rows -> {
                    if (active != request || active.isCanceled()) return;
                    if (rows.isEmpty()) failure(reason);
                    else showProduct(rows.get(0), false);
                });
            }
        });
    }

    private void actions(boolean enabled) {
        ui.add.setEnabled(enabled);
        ui.add.setAlpha(enabled ? 1f : .45f);
        ui.buy.setEnabled(enabled);
        ui.buy.setAlpha(enabled ? 1f : .45f);
    }

    private void showProduct(Product p, boolean online) {
        ui.body.setVisibility(View.VISIBLE);
        ui.status.setVisibility(online ? View.GONE : View.VISIBLE);
        if (!online) Feedback.status(ui.status, getString(R.string.cached_detail), true);
        ui.retry.setVisibility(online ? View.GONE : View.VISIBLE);
        gallery(p);
        reviews(online);
        ui.name.setText(p.name);
        Interests user = new Interests(this);
        user.remember(Interests.VISITS, String.valueOf(id));
        favorite(user.list(Interests.FAVORITES).contains(String.valueOf(id)));
        ui.favorite.setOnClickListener(v -> {
            boolean added = user.toggle(id);
            favorite(added);
            Toast.makeText(this, added ? "已收藏" : "已取消收藏", Toast.LENGTH_SHORT).show();
        });
        PriceFormatter.setPrice(ui.price, p.price, 26);
        boolean sale = p.originalPrice != null && p.originalPrice.compareTo(p.price) > 0;
        PriceFormatter.setOriginal(ui.original, p.originalPrice);
        ui.original.setVisibility(sale ? View.VISIBLE : View.GONE);
        ui.offer.setText(sale ? "直降 ¥" + p.originalPrice.subtract(p.price) : p.category);
        ui.info.setText("已售 " + p.sales);
        String description = p.description == null ? "" : p.description.trim();
        ui.subtitle.setText(description.isEmpty() ? p.category : description);
        ui.delivery.setText(AddressForm.destination(this));
        ui.delivery.setOnClickListener(v -> startActivity(new Intent(this, AddressActivity.class)));
        ui.stock.setText(!online ? "联网后可查看最新库存" : p.stock > 0 ? "现货  ·  库存 " + p.stock + " 件" : "暂时缺货");
        quantity = Math.max(1, Math.min(quantity, p.stock));
        selected();
        ui.sku.setEnabled(online && p.stock > 0);
        ui.sku.setOnClickListener(v -> choose(p));
        ui.table.removeAllViews();
        parameter("商品编号", String.valueOf(p.id));
        parameter("商品分类", p.category);
        parameter("商品名称", p.name);
        parameter("规格", "标准款");
        parameter("库存", p.stock + " 件");
        ui.points.removeAllViews();
        TextView heading = label("商品亮点");
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        ui.points.addView(heading);
        for (String part : description.split("[。；\n]+")) {
            if (part.trim().isEmpty()) continue;
            TextView point = label(part.trim());
            point.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_bag, 0, 0, 0);
            point.setCompoundDrawablePadding(dp(10));
            ui.points.addView(point);
        }
        if (ui.points.getChildCount() == 1) ui.points.addView(label(p.category + " · " + p.name));
        ProductActions.cover(ui.photo, p.cover);
        ui.caption.setText(p.name);
        ui.buy.setText(!online ? "联网后购买" : getString(p.stock == 0 ? R.string.sold_out : R.string.buy));
        actions(online && p.stock > 0);
    }

    private int quantity = 1;
    private Call<?> cartRequest, reviewRequest;
    private final Runnable rotate = new Runnable() {
        @Override public void run() {
            if (ui.gallery.getAdapter() == null || ui.gallery.getAdapter().getItemCount() < 2) return;
            if (ui.gallery.getScrollState() == ViewPager2.SCROLL_STATE_IDLE && ui.body.getScrollY() == 0
                    && ui.gallery.hasWindowFocus() && !ui.gallery.isPressed()) {
                int page = (ui.gallery.getCurrentItem() + 1) % ui.gallery.getAdapter().getItemCount();
                ui.gallery.setCurrentItem(page, page != 0);
            }
            ui.gallery.postDelayed(this, 5000);
        }
    };

    private final ViewPager2.OnPageChangeCallback pages = new ViewPager2.OnPageChangeCallback() {
        @Override public void onPageSelected(int position) {
            ui.page.setText((position + 1) + " / " + ui.gallery.getAdapter().getItemCount());
        }
    };

    private void gallery(Product product) {
        List<String> paths = new java.util.ArrayList<>();
        if (product.cover != null && !product.cover.isEmpty()) paths.add(product.cover);
        if (product.gallery != null && !product.gallery.isEmpty())
            paths.addAll(java.util.Arrays.asList(product.gallery.split(",")));
        if (paths.isEmpty()) paths.add("");
        ui.gallery.removeCallbacks(rotate);
        ui.gallery.unregisterOnPageChangeCallback(pages);
        ui.gallery.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public int getItemCount() { return paths.size(); }
            @Override public RecyclerView.ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int type) {
                ImageView image = new ImageView(parent.getContext());
                image.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1, -1));
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                return new RecyclerView.ViewHolder(image) {};
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                var image = (ImageView) holder.itemView;
                String path = paths.get(position);
                image.setContentDescription(product.name + " 图片 " + (position + 1));
                ProductActions.cover(image, path);
                image.setOnClickListener(v -> {
                    var dialog = new android.app.Dialog(ProductDetailActivity.this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
                    ImageView large = new ImageView(ProductDetailActivity.this);
                    large.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    ProductActions.cover(large, path);
                    large.setOnClickListener(t -> dialog.dismiss());
                    dialog.setContentView(large);
                    dialog.show();
                });
            }
        });
        ui.gallery.registerOnPageChangeCallback(pages);
        pages.onPageSelected(0);
        if (paths.size() > 1 && getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))
            ui.gallery.postDelayed(rotate, 5000);
    }

    @Override protected void onPause() {
        ui.gallery.removeCallbacks(rotate);
        super.onPause();
    }

    private void reviews(boolean online) {
        if (reviewRequest != null) reviewRequest.cancel();
        ui.reviews.removeAllViews();
        ui.reviews.setVisibility(View.GONE);
        if (!online) return;
        var call = RetrofitClient.API.reviews(id);
        reviewRequest = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<Review> rows) {
                ui.reviews.setVisibility(View.VISIBLE);
                var header = label(rows.isEmpty() ? "商品评价  ·  暂无评价" : "商品评价  ·  最近 " + rows.size() + " 条");
                header.setTypeface(null, android.graphics.Typeface.BOLD);
                ui.reviews.addView(header);
                var comments = new java.util.ArrayList<String>();
                for (var r : rows) {
                    String stars = "★★★★★".substring(0, Math.max(0, Math.min(5, r.rating)));
                    comments.add(stars + "   " + Receipt.time(r.createdAt).substring(0, 10) + "\n" + r.content);
                }
                if (!comments.isEmpty()) {
                    var first = label(comments.get(0));
                    first.setMaxLines(4);
                    ui.reviews.addView(first);
                    var all = label("查看评价  ›");
                    all.setTextColor(getColor(R.color.brand));
                    all.setOnClickListener(v -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(ProductDetailActivity.this)
                            .setTitle("商品评价").setItems(comments.toArray(new String[0]), null).setPositiveButton("关闭", null).show());
                    ui.reviews.addView(all);
                }
            }
            @Override public void failure(String message) {
                ui.reviews.setVisibility(View.VISIBLE);
                var retry = label("");
                Feedback.status(retry, "暂时看不到评价，点此重新加载", true);
                retry.setOnClickListener(v -> reviews(true));
                ui.reviews.addView(retry);
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("quantity", quantity);
        super.onSaveInstanceState(out);
    }

    private void navigate(boolean cart) {
        startActivity(new Intent(this, MainActivity.class).putExtra("cart", cart)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void refreshCart() {
        if (isDestroyed() || isFinishing()) return;
        if (cartRequest != null) cartRequest.cancel();
        var call = RetrofitClient.API.cart();
        cartRequest = call;
        call.enqueue(new ApiCallback<>() {
            @Override public void success(List<CartLine> lines) {
                int count = lines.stream().mapToInt(line -> line.quantity).sum();
                ui.cartCount.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
                ui.cartCount.setText(count > 99 ? "99+" : String.valueOf(count));
            }
            @Override public void failure(String message) { ui.cartCount.setVisibility(View.GONE); }
        });
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(getColor(R.color.ink));
        view.setPadding(dp(10), dp(12), dp(10), dp(12));
        return view;
    }

    private void parameter(String key, String value) {
        LinearLayout row = new LinearLayout(this);
        TextView name = label(key);
        name.setBackgroundResource(R.color.input);
        row.addView(name, new LinearLayout.LayoutParams(0, -1, 3));
        row.addView(label(value), new LinearLayout.LayoutParams(0, -2, 7));
        ui.table.addView(row);
        View line = new View(this);
        line.setBackgroundResource(R.color.divider);
        ui.table.addView(line, -1, dp(1));
    }

    private void tab(boolean specs) {
        ui.spec.setTextColor(getColor(specs ? R.color.brand : R.color.secondary));
        ui.story.setTextColor(getColor(specs ? R.color.secondary : R.color.brand));
        ui.table.setVisibility(specs ? View.VISIBLE : View.GONE);
        for (View v : new View[]{ui.points, ui.photo, ui.caption})
            v.setVisibility(specs ? View.GONE : View.VISIBLE);
    }

    private void selected() { ui.sku.setText("标准款，" + quantity + " 件"); }

    private void choose(Product p) {
        var dialog = new BottomSheetDialog(this);
        var sheet = SheetProductBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        ProductActions.cover(sheet.cover, p.cover);
        sheet.limit.setText("数量 · 库存 " + p.stock);
        int[] count = {quantity};
        Runnable render = () -> {
            sheet.count.setText(String.valueOf(count[0]));
            sheet.minus.setEnabled(count[0] > 1);
            sheet.plus.setEnabled(count[0] < p.stock);
            PriceFormatter.setTotal(sheet.amount, p.price.multiply(java.math.BigDecimal.valueOf(count[0])));
        };
        sheet.minus.setOnClickListener(v -> { count[0]--; render.run(); });
        sheet.plus.setOnClickListener(v -> { count[0]++; render.run(); });
        sheet.confirm.setOnClickListener(v -> {
            quantity = count[0];
            selected();
            dialog.dismiss();
        });
        render.run();
        dialog.show();
    }

    @Override protected void onDestroy() {
        if (cartRequest != null) cartRequest.cancel();
        if (request != null) request.cancel();
        if (reviewRequest != null) reviewRequest.cancel();
        ui.gallery.removeCallbacks(rotate);
        super.onDestroy();
    }
}
