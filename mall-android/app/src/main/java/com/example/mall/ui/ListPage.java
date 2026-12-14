package com.example.mall.ui;

import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.mall.R;
import com.example.mall.databinding.FragmentListBinding;
import com.example.mall.model.Result;
import com.example.mall.network.ApiCallback;
import java.util.List;
import retrofit2.Call;

abstract class ListPage<T> extends Fragment {
    FragmentListBinding binding;
    private Call<Result<List<T>>> request;

    ListPage() { super(R.layout.fragment_list); }
    abstract Call<Result<List<T>>> fetch();
    abstract void display(List<T> data);
    int columns() { return 2; }
    boolean cart() { return false; }

    @Override public void onViewCreated(View view, Bundle state) {
        binding = FragmentListBinding.bind(view);
        binding.products.setLayoutManager(new GridLayoutManager(requireContext(), columns()));
    }

    @Override public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (request != null) request.cancel();
        binding.products.setAdapter(null);
        binding.filters.setVisibility(View.GONE);
        binding.status.setVisibility(View.VISIBLE);
        binding.status.setText(R.string.loading);
        binding.retry.setVisibility(View.GONE);
        request = fetch();
        request.enqueue(new ApiCallback<>() {
            @Override public void success(List<T> data) {
                if (data == null || data.isEmpty()) {
                    binding.status.setText(cart() ? R.string.cart_empty : R.string.empty);
                    binding.retry.setText(cart() ? R.string.shopping : R.string.retry);
                    binding.retry.setVisibility(View.VISIBLE);
                    binding.retry.setOnClickListener(v -> {
                        if (cart()) ((MainActivity) requireActivity()).showHome();
                        else load();
                    });
                } else {
                    binding.status.setVisibility(View.GONE);
                    display(data);
                }
            }

            @Override public void failure(String message) {
                binding.status.setText(message);
                binding.retry.setText(R.string.retry);
                binding.retry.setVisibility(View.VISIBLE);
                binding.retry.setOnClickListener(v -> load());
            }
        });
    }

    @Override public void onDestroyView() {
        if (request != null) request.cancel();
        binding = null;
        super.onDestroyView();
    }
}
