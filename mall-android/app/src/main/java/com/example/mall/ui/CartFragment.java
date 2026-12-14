package com.example.mall.ui;

import android.view.*;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.mall.R;
import com.example.mall.databinding.ItemProductBinding;
import com.example.mall.model.Result;
import com.example.mall.model.ShopModels.Line;
import com.example.mall.network.*;
import java.util.List;
import retrofit2.Call;

public class CartFragment extends ListPage<Line> {
    @Override Call<Result<List<Line>>> fetch() { return RetrofitClient.API.cart(); }
    @Override int columns() { return 1; }
    @Override boolean cart() { return true; }

    private static class Holder extends RecyclerView.ViewHolder {
        final ItemProductBinding row;
        Holder(ItemProductBinding row) {
            super(row.getRoot());
            this.row = row;
        }
    }

    @Override void display(List<Line> data) {
        binding.products.setAdapter(new RecyclerView.Adapter<Holder>() {
            @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
                return new Holder(ItemProductBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            }

            @Override public void onBindViewHolder(Holder holder, int position) {
                var row = holder.row;
                Line line = data.get(position);
                row.name.setText(getString(R.string.cart_info, line.name, line.quantity));
                row.price.setText(getString(R.string.price, line.price));
                row.info.setText(!line.published ? "已下架" : line.stock < line.quantity ? "库存不足" : "库存 " + line.stock);
                String url = line.cover != null && line.cover.startsWith("/api/covers/")
                        ? ApiConfig.BASE_URL + line.cover.substring(1) : null;
                Glide.with(row.icon).load(url).placeholder(R.drawable.ic_package)
                        .error(R.drawable.ic_package).into(row.icon);
            }

            @Override public int getItemCount() { return data.size(); }
        });
    }
}
