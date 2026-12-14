package com.example.mall;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/products")
public class AdminController {
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final OrderItemRepository orderItems;
    private final String key;
    static final String PREFIX = "/api/covers/";

    public AdminController(ProductRepository products, ProductImageRepository images,
                           OrderItemRepository orderItems, @Value("${mall.admin-key}") String key) {
        this.products = products;
        this.images = images;
        this.key = key;
        this.orderItems = orderItems;
    }

    private void authorize(String header) {
        if (key.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        if (!MessageDigest.isEqual(("Bearer " + key).getBytes(StandardCharsets.UTF_8),
                header.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    @GetMapping
    public Result<List<Product>> all(@RequestHeader(defaultValue = "") String authorization) {
        authorize(authorization);
        return Result.ok(products.findAll(Sort.by("id").descending()));
    }

    private Product require(long id) {
        return products.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PatchMapping("/{id}/publication")
    @Transactional
    public Result<Product> publish(@RequestHeader(defaultValue = "") String authorization,
                                   @PathVariable long id, @RequestParam boolean published) {
        authorize(authorization);
        Product p = require(id);
        p.published = published;
        return Result.ok(p);
    }

    public record Form(String name, String category, String description, BigDecimal price,
                       BigDecimal originalPrice, Integer stock, Boolean published, MultipartFile image) {}

    @PostMapping({"", "/{id}"})
    @Transactional
    public Result<Product> save(@RequestHeader(defaultValue = "") String authorization,
                                @PathVariable(required = false) Long id, @ModelAttribute Form form) {
        authorize(authorization);
        Product p = id == null ? new Product() : require(id);
        p.name = field(form.name(), 80);
        p.category = field(form.category(), 40);
        p.description = form.description() == null ? "" : form.description().strip();
        if (p.description.length() > 255) throw bad("简介最多 255 字");
        p.price = money(form.price());
        p.originalPrice = form.originalPrice() == null ? p.price : money(form.originalPrice());
        if (p.originalPrice.compareTo(p.price) < 0) throw bad("原价不能低于售价");
        if (form.stock() == null || form.stock() < 0) throw bad("库存必须为非负整数");
        p.stock = form.stock();
        if (form.published() == null) throw bad("请选择上架状态");
        p.published = form.published();
        if (p.cover == null) p.cover = "";
        if (form.image() != null && !form.image().isEmpty()) {
            ProductImage image = readImage(form.image());
            if (p.cover.startsWith(PREFIX) && !orderItems.existsByCover(p.cover)) {
                images.deleteById(p.cover.substring(PREFIX.length()));
            }
            images.save(image);
            p.cover = PREFIX + image.id;
        }
        return Result.ok(products.save(p));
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
                image.id = UUID.randomUUID().toString();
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
