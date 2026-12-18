package com.example.mall.service;

import com.example.mall.dto.CarouselForm;
import com.example.mall.dto.CarouselView;
import com.example.mall.entity.*;
import com.example.mall.repository.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class CarouselService {
    private static final long HOME = 1L;
    private final CarouselRepository settings;
    private final CarouselItemRepository entries;
    private final ProductRepository products;
    private final Clock clock;

    public CarouselService(CarouselRepository settings, CarouselItemRepository entries,
                           ProductRepository products, Clock clock) {
        this.settings = settings;
        this.entries = entries;
        this.products = products;
        this.clock = clock;
    }

    public CarouselView.Display display() {
        if (!settings.findById(HOME).map(c -> c.enabled).orElse(true))
            return new CarouselView.Display("OFF", List.of());
        var ids = entries.activeProducts(clock.millis());
        return new CarouselView.Display(ids.isEmpty() ? "AUTO" : "CURATED", ids);
    }

    public CarouselView view() {
        boolean enabled = settings.findById(HOME).map(c -> c.enabled).orElse(true);
        var items = entries.findAllByOrderBySortOrderAscIdAsc();
        Map<Long, Product> catalog = new HashMap<>();
        products.findAllById(items.stream().map(i -> i.productId).distinct().toList())
                .forEach(p -> catalog.put(p.id, p));
        long now = clock.millis();
        Set<Long> selected = new LinkedHashSet<>();
        List<CarouselView.Row> rows = new ArrayList<>();
        for (var item : items) {
            Product p = catalog.get(item.productId);
            boolean available = p != null && p.published && p.stock > 0;
            String status;
            if (p == null) status = "商品不存在";
            else if (!p.published) status = "已下架";
            else if (p.stock <= 0) status = "已售罄";
            else if (!item.enabled) status = "已停用";
            else if (!enabled) status = "整栏关闭";
            else if (item.startsAt != null && now < item.startsAt) status = "未开始";
            else if (item.endsAt != null && now >= item.endsAt) status = "已结束";
            else if (selected.contains(p.id)) status = "商品重复";
            else if (selected.size() >= 4) status = "超出四张";
            else {
                selected.add(p.id);
                status = "展示中";
            }
            rows.add(new CarouselView.Row(item.id, item.revision, item.productId, item.sortOrder, item.enabled,
                    instant(item.startsAt), instant(item.endsAt), p, available, status));
        }
        String mode = !enabled ? "OFF" : selected.isEmpty() ? "AUTO" : "CURATED";
        return new CarouselView(enabled, now, new CarouselView.Display(mode, List.copyOf(selected)), rows);
    }

    private Instant instant(Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis);
    }

    @Transactional
    public void toggle(boolean enabled) {
        Carousel config = new Carousel();
        config.id = HOME;
        config.enabled = enabled;
        settings.save(config);
    }

    private CarouselItem find(long id, Long revision) {
        var item = entries.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (revision == null || revision != item.revision)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "轮播条目已变化，请刷新后重试");
        return item;
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private Long millis(OffsetDateTime value) {
        if (value == null) return null;
        try {
            return value.toInstant().toEpochMilli();
        } catch (ArithmeticException ex) {
            throw bad("排期超出有效范围");
        }
    }

    @Transactional
    public long save(Long id, Long revision, CarouselForm form) {
        CarouselItem item = id == null ? new CarouselItem() : find(id, revision);
        if (form.productId() == null) throw bad("请选择商品");
        if (form.sortOrder() == null || form.sortOrder() < 0) throw bad("排序必须是非负整数");
        if (form.enabled() == null) throw bad("请选择启停状态");
        Long start = millis(form.startsAt()), end = millis(form.endsAt());
        if (start != null && end != null && end <= start) throw bad("结束时间必须晚于开始时间");
        if (form.enabled() || !form.productId().equals(item.productId)) {
            products.findByIdAndPublishedTrue(form.productId()).orElseThrow(() -> bad("请选择已上架商品"));
        }
        item.productId = form.productId();
        item.enabled = form.enabled();
        item.sortOrder = form.sortOrder();
        item.startsAt = start;
        item.endsAt = end;
        return entries.saveAndFlush(item).id;
    }

    @Transactional
    public void delete(long id, long revision) {
        entries.delete(find(id, revision));
    }
}
