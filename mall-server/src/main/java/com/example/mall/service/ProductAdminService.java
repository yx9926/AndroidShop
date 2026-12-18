package com.example.mall.service;

import com.example.mall.dto.ProductForm;
import com.example.mall.entity.Product;
import com.example.mall.entity.ProductImage;
import com.example.mall.repository.OrderItemRepository;
import com.example.mall.repository.ProductImageRepository;
import com.example.mall.repository.ProductRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductAdminService {
    private static final int STOCK_LIMIT = 100_000_000;

    @Transactional(readOnly = true)
    public long capacity(long id) {
        if (!products.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return Math.max(0L, STOCK_LIMIT - orderItems.outstandingQuantity(id));
    }
    private final OssCovers oss;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final OrderItemRepository orderItems;

    public ProductAdminService(ProductRepository products, ProductImageRepository images,
                           OrderItemRepository orderItems, OssCovers oss) {
        this.oss = oss;
        this.products = products;
        this.images = images;
        this.orderItems = orderItems;
    }

    @Transactional
    public Product gallery(long id, MultipartFile file, boolean clear) {
        Product p = require(id);
        var paths = new java.util.ArrayList<String>();
        if (p.gallery != null && !p.gallery.isBlank()) paths.addAll(List.of(p.gallery.split(",")));
        if (clear) {
            for (String path : paths) oss.deleteAfterCommit(path.substring(ProductService.COVER_PATH.length()));
            paths.clear();
        } else {
            if (file == null || file.isEmpty() || paths.size() >= 5) throw bad("最多添加 5 张附图");
            var image = readImage(file);
            oss.upload(image);
            paths.add(ProductService.COVER_PATH + image.id);
        }
        p.gallery = String.join(",", paths);
        return p;
    }

    public List<Product> all() {
        return products.findAll(Sort.by("id").descending());
    }

    private Product require(long id) {
        return products.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Product publish(long id, boolean published) {
        Product p = require(id);
        p.published = published;
        return p;
    }

    @Transactional
    public Product save(Long id, ProductForm form) {
        ProductImage image = form.image() == null || form.image().isEmpty() ? null : readImage(form.image());
        if (image != null) oss.upload(image);
        Product p = id == null ? new Product() : require(id);
        if (id != null && !Integer.valueOf(p.stock).equals(form.expectedStock()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "库存已变化，请关闭编辑框并刷新商品列表后重试");
        p.name = field(form.name(), 80);
        p.category = field(form.category(), 40);
        p.description = form.description() == null ? "" : form.description().strip();
        if (p.description.length() > 255) throw bad("简介最多 255 字");
        p.price = money(form.price());
        p.originalPrice = form.originalPrice() == null ? p.price : money(form.originalPrice());
        if (p.originalPrice.compareTo(p.price) < 0) throw bad("原价不能低于售价");
        if (form.stock() == null || form.stock() < 0) throw bad("库存必须为非负整数");
        // 只在新增或补货时占用容量。历史超限商品仍可改价、改名或逐步调低库存。
        if (id == null || form.stock() > p.stock) {
            if (form.stock() > STOCK_LIMIT) throw bad("库存不能超过一亿件");
            // 持有商品行锁，已完成但仍可退款的订单也要预留回补空间。
            long reserved = id == null ? 0 : orderItems.outstandingQuantity(id);
            if (reserved > STOCK_LIMIT - form.stock())
                throw bad("需预留 " + reserved + " 件订单回补空间，库存与预留合计不能超过一亿件");
        }
        p.stock = form.stock();
        if (form.published() == null) throw bad("请选择上架状态");
        p.published = form.published();
        if (p.cover == null) p.cover = "";
        if (image != null) {
            if (p.cover.startsWith(ProductService.COVER_PATH) && !orderItems.existsByCover(p.cover)) {
                String oldId = p.cover.substring(ProductService.COVER_PATH.length());
                if (oldId.startsWith("oss-")) oss.deleteAfterCommit(oldId);
                else images.deleteById(oldId);
            }
            p.cover = ProductService.COVER_PATH + image.id;
        }
        return products.save(p);
    }

    private static String field(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max)
            throw bad("请检查名称和分类的内容及长度");
        return value.strip();
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.scale() > 2 || value.precision() - value.scale() > 10)
            throw bad("金额必须大于零，最多十位整数和两位小数");
        return value;
    }

    private static ProductImage readImage(MultipartFile file) {
        try (var input = file.getInputStream(); var stream = ImageIO.createImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw bad("请选择 JPEG 或 PNG 图片");
            var reader = readers.next();
            try {
                reader.setInput(stream);
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("jpeg") && !format.equalsIgnoreCase("png"))
                    throw bad("仅支持 JPEG 或 PNG");
                if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096)
                    throw bad("图片宽高不能超过 4096 像素");
                reader.read(0);
                ProductImage image = new ProductImage();
                image.id = "oss-" + UUID.randomUUID();
                image.content = file.getBytes();
                image.mediaType = format.equalsIgnoreCase("png") ? "image/png" : "image/jpeg";
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw bad("图片读取失败");
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
