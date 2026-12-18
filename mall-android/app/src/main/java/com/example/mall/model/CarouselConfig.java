package com.example.mall.model;

import java.util.*;
import java.util.function.Supplier;

public class CarouselConfig {
    public String mode;
    public List<Long> productIds;

    public boolean valid() {
        return "OFF".equals(mode) || "AUTO".equals(mode)
                || ("CURATED".equals(mode) && productIds != null);
    }

    public List<Product> select(List<Product> catalog, Supplier<List<Product>> recommend) {
        if ("OFF".equals(mode)) return Collections.emptyList();
        if ("CURATED".equals(mode) && productIds != null) {
            Map<Long, Product> available = new HashMap<>();
            for (Product p : catalog) if (p.stock > 0) available.put(p.id, p);
            List<Product> picks = new ArrayList<>();
            for (Long id : productIds) {
                Product p = available.remove(id);
                if (p != null) picks.add(p);
                if (picks.size() == 4) break;
            }
            if (!picks.isEmpty()) return picks;
        }
        return recommend.get();
    }
}
