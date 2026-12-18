package com.example.mall.repository;

import com.example.mall.entity.CarouselItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarouselItemRepository extends JpaRepository<CarouselItem, Long> {
    // 先按商品去重，再按首条有效配置排序，避免重复商品挤占四个展示名额。
    @org.springframework.data.jpa.repository.Query(value = """
        select product_id from (
          select i.product_id, i.sort_order, i.id,
                 row_number() over(partition by i.product_id order by i.sort_order, i.id) as position_no
          from home_carousel_items i join products p on p.id = i.product_id
          where i.enabled and p.published and p.stock > 0
            and (i.starts_at is null or i.starts_at <= :now)
            and (i.ends_at is null or i.ends_at > :now)
        ) ranked where position_no = 1 order by sort_order, id limit 4
        """, nativeQuery = true)
    java.util.List<Long> activeProducts(long now);

    java.util.List<CarouselItem> findAllByOrderBySortOrderAscIdAsc();
}
