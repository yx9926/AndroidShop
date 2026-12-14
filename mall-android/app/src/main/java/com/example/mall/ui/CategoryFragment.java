package com.example.mall.ui;

import android.view.View;
import com.example.mall.model.Product;
import com.google.android.material.chip.Chip;
import java.util.*;

public class CategoryFragment extends HomeFragment {
    private String selected;

    @Override void display(List<Product> products) {
        Map<String, List<Product>> groups = new LinkedHashMap<>();
        for (Product p : products) groups.computeIfAbsent(p.category, k -> new ArrayList<>()).add(p);
        if (!groups.containsKey(selected)) selected = groups.keySet().iterator().next();
        binding.filters.setVisibility(View.VISIBLE);
        binding.chips.removeAllViews();
        for (String category : groups.keySet()) {
            Chip chip = new Chip(requireContext());
            chip.setId(View.generateViewId());
            chip.setText(category);
            chip.setCheckable(true);
            chip.setChecked(category.equals(selected));
            chip.setOnClickListener(v -> {
                selected = category;
                super.display(groups.get(category));
            });
            binding.chips.addView(chip);
        }
        super.display(groups.get(selected));
    }
}
