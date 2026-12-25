package com.example.mall.service;

import com.example.mall.dto.OrderDetail;
import com.example.mall.entity.Order;
import com.example.mall.repository.OrderItemRepository;
import com.example.mall.repository.OrderRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository orders;
    private final OrderItemRepository items;

    private final PurchaseGuard guard;
    private final MemberService members;

    public OrderService(OrderRepository orders, OrderItemRepository items, PurchaseGuard guard, MemberService members) {
        this.guard = guard;
        this.members = members;
        this.orders = orders;
        this.items = items;
    }

    public List<Order> list(long userId) {
        return orders.findByUserIdOrderByCreatedAtDescIdDesc(userId);
    }

    public List<Order> all() {
        return orders.findAllByOrderByCreatedAtDescIdDesc();
    }

    @Transactional
    public Order advance(long userId, long id, String action) {
        Order order = locked(id);
        if (order.userId != userId) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (order.status == Order.Status.待付款) {
            if (expired(order)) return close(order, "超时未付款");
            if ("cancel".equals(action)) return close(order, "买家取消");
        }
        return buyerTransition(order, action);
    }

    @Transactional
    public Order ship(long id) {
        Order order = locked(id);
        if (order.status != Order.Status.待发货)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有待发货订单可以发货，请刷新后再试");
        order.shippedAt = java.time.LocalDateTime.now();
        return progress(order, Order.Status.待收货);
    }

    private boolean expired(Order order) {
        return !order.createdAt.plusMinutes(30).isAfter(java.time.LocalDateTime.now());
    }

    @Transactional
    public void expire(long id) {
        Order order = locked(id);
        if (order.status == Order.Status.待付款 && expired(order)) close(order, "超时未付款");
    }

    private Order close(Order order, String reason) {
        var lines = items.findByOrderIdOrderById(order.id);
        lines.sort(java.util.Comparator.comparing(line -> line.productId));
        for (var line : lines) {
            var product = guard.lockProduct(line.productId);
            if ((long) product.stock + line.quantity > Integer.MAX_VALUE)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "库存回补超出容量，请联系管理员核对库存后重试");
            product.stock = Math.addExact(product.stock, line.quantity);
            product.sales = Math.max(0, product.sales - line.quantity);
        }
        members.release(order);
        order.closedAt = java.time.LocalDateTime.now();
        order.closeReason = reason;
        order.status = order.paidAt == null ? Order.Status.已取消 : Order.Status.已退款;
        members.notifyUser(order.userId, order.id, order.status + " · " + reason);
        return order;
    }

    @Transactional
    public Order refund(long user, long id, String reason) {
        Order order = locked(id);
        if (order.userId != user) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (order.paidAt == null || !List.of(Order.Status.待发货, Order.Status.待收货, Order.Status.待完成,
                Order.Status.已完成).contains(order.status)) throw PurchaseGuard.invalid("当前状态不能退款");
        if (reason == null || reason.isBlank() || reason.length() > 200) throw PurchaseGuard.invalid("请输入退款原因，最多 200 字");
        order.beforeRefund = order.status.name();
        order.refundAt = java.time.LocalDateTime.now();
        order.refundReason = reason.strip();
        order.refundResult = null;
        order.status = Order.Status.退款审核中;
        members.notifyUser(user, id, "已提交整单退款申请");
        return order;
    }

    @Transactional
    public Order audit(long id, boolean approve) {
        Order order = locked(id);
        if (order.status != Order.Status.退款审核中) throw new ResponseStatusException(HttpStatus.CONFLICT, "该申请已处理");
        order.refundResult = approve ? "已同意退款" : "退款申请未通过";
        if (approve) return close(order, order.refundResult);
        order.status = Order.Status.valueOf(order.beforeRefund);
        members.notifyUser(order.userId, id, order.refundResult);
        return order;
    }

    private Order locked(long id) {
        return orders.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Order buyerTransition(Order order, String action) {
        var now = java.time.LocalDateTime.now();
        switch (order.status) {
            case 待付款 -> {
                require(action, "pay");
                order.paidAt = now;
                return progress(order, Order.Status.待发货);
            }
            case 待收货 -> {
                require(action, "receive");
                order.receivedAt = now;
                return progress(order, Order.Status.待完成);
            }
            case 待完成 -> {
                require(action, "complete");
                order.completedAt = now;
                return progress(order, Order.Status.已完成);
            }
            default -> throw new ResponseStatusException(HttpStatus.CONFLICT, "当前订单状态不支持该操作");
        }
    }

    private Order progress(Order order, Order.Status status) {
        order.status = status;
        members.notifyUser(order.userId, order.id, "订单进度 · " + status);
        return order;
    }

    private static void require(String actual, String expected) {
        if (!expected.equals(actual))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单状态不匹配，请刷新后再试");
    }

    public OrderDetail detail(long userId, long id) {
        Order order = orders.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var lines = items.findByOrderIdOrderById(id);
        if (order.status == Order.Status.已完成) {
            var reviewed = members.reviewedProducts(id);
            lines.forEach(line -> line.reviewed = reviewed.contains(line.productId));
        }
        return new OrderDetail(order, lines);
    }
}
