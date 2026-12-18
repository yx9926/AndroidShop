package com.example.mall.service;

import com.example.mall.dto.CheckoutRequest;
import com.example.mall.entity.CartItem;
import com.example.mall.entity.Order;
import com.example.mall.entity.OrderItem;
import com.example.mall.entity.Product;
import com.example.mall.repository.CartItemRepository;
import com.example.mall.repository.OrderItemRepository;
import com.example.mall.repository.OrderRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static com.example.mall.service.PurchaseGuard.invalid;

@Service
public class CheckoutService {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final CartItemRepository cart;
    private final PurchaseGuard guard;
    private final ObjectMapper json;
    private final MemberService members;

    public CheckoutService(OrderRepository orders, OrderItemRepository items, CartItemRepository cart,
                           PurchaseGuard guard, ObjectMapper json, MemberService members) {
        this.members = members;
        this.orders = orders;
        this.items = items;
        this.cart = cart;
        this.guard = guard;
        this.json = json;
    }

    @Transactional
    public Order create(long userId, CheckoutRequest input) {
        if (input.requestId() == null || !input.requestId().matches("[a-zA-Z0-9_-]{1,64}"))
            throw invalid("请提供有效的请求号");
        guard.lockUser(userId);
        String hash = fingerprint(input);
        Order previous = orders.findByUserIdAndRequestId(userId, input.requestId()).orElse(null);
        if (previous != null) {
            if (!hash.equals(previous.requestHash)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "请求号已用于其他订单");
            }
            return previous;
        }

        if (input.expectedTotal() == null) throw invalid("请提供结算总金额");
        Order order = new Order();
        order.requestId = input.requestId();
        order.requestHash = hash;
        order.userId = userId;
        order.receiver = required(input.receiver(), 60);
        order.phone = required(input.phone(), 24);
        if (!order.phone.matches("[+]?[0-9][0-9 -]{5,22}[0-9]")) throw invalid("请填写正确的联系电话");
        order.address = required(input.address(), 255);
        order.orderNo = UUID.randomUUID().toString().replace("-", "");
        order.createdAt = LocalDateTime.now();
        order.total = BigDecimal.ZERO;

        List<OrderItem> lines = new ArrayList<>();
        List<CartItem> selected = List.of();
        if (input.cartItemIds() == null) {
            if (input.quantity() == null) throw invalid("请提供购买数量");
            lines.add(reserve(input.productId(), input.quantity()));
        } else {
            List<Long> ids = input.cartItemIds();
            if (input.productId() != null || input.quantity() != null || ids.isEmpty()
                    || ids.contains(null) || new HashSet<>(ids).size() != ids.size()) {
                throw invalid("请选择一种结算方式，购物车项不能为空或重复");
            }
            selected = cart.findByUserIdAndIdInOrderByProductId(userId, ids);
            if (selected.size() != ids.size() || selected.stream().anyMatch(i -> !i.checked))
                throw invalid("购物车商品不存在或未勾选");
            if (input.expectedPrices() == null || input.expectedPrices().size() != ids.size())
                throw invalid("请提供每个购物车项的单价");
            for (CartItem item : selected) {
                BigDecimal expected = input.expectedPrices().get(item.id);
                if (expected == null) throw invalid("缺少购物车项单价");
                OrderItem line = reserve(item.productId, item.quantity);
                if (expected.compareTo(line.price) != 0)
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "金额已变化，请重新确认订单");
                lines.add(line);
            }
        }

        for (OrderItem line : lines) {
            order.total = order.total.add(line.price.multiply(BigDecimal.valueOf(line.quantity)));
        }
        if (order.total.compareTo(new BigDecimal("9999999999.99")) > 0) throw invalid("订单金额超出上限");
        var voucher = members.apply(order, input.couponId());
        if (input.expectedTotal().compareTo(order.total) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "金额已变化，请重新确认订单");
        }
        orders.save(order);
        if (voucher != null) voucher.orderId = order.id;
        members.notifyUser(userId, order.id, "订单已提交，请在 30 分钟内付款");
        for (OrderItem line : lines) line.orderId = order.id;
        items.saveAll(lines);
        cart.deleteAll(selected);
        return order;
    }

    private OrderItem reserve(Long productId, int quantity) {
        Product product = guard.lockProduct(productId);
        OrderItem line = new OrderItem();
        line.productId = product.id;
        line.name = product.name;
        line.cover = product.cover;
        line.price = product.price;
        line.quantity = guard.quantity(product, quantity);
        if (product.sales > Integer.MAX_VALUE - quantity) throw invalid("销量超出上限");
        product.stock -= quantity;
        product.sales += quantity;
        return line;
    }

    private static String required(String value, int limit) {
        if (value == null || value.isBlank() || value.strip().length() > limit)
            throw invalid("请检查收货人、电话和地址");
        return value.strip();
    }

    private String fingerprint(CheckoutRequest input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(input)));
        } catch (NoSuchAlgorithmException | JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
