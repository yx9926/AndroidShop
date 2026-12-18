package com.example.mall.service;

import com.example.mall.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static com.example.mall.service.PurchaseGuard.invalid;

@Service
@Transactional
public class MemberService {
    private final EntityManager db;
    private final PurchaseGuard guard;

    public MemberService(EntityManager db, PurchaseGuard guard) {
        this.db = db;
        this.guard = guard;
    }

    public void notifyUser(long user, Long order, String text) {
        Notice notice = new Notice();
        notice.userId = user;
        notice.orderId = order;
        notice.content = text;
        notice.createdAt = LocalDateTime.now();
        db.persist(notice);
    }

    public List<Notice> messages(long user) {
        return db.createQuery("from Notice n where n.userId=:u order by n.id desc", Notice.class)
                .setParameter("u", user).setMaxResults(100).getResultList();
    }

    public void markRead(long user) {
        db.createQuery("update Notice n set n.seen=true where n.userId=:u and n.seen=false")
                .setParameter("u", user).executeUpdate();
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void initialOffers() {
        if (db.createQuery("select count(o) from Offer o where o.welcome=false", Long.class).getSingleResult() == 0) {
            publish(BigDecimal.valueOf(50), BigDecimal.valueOf(5), 30);
            publish(BigDecimal.valueOf(100), BigDecimal.valueOf(15), 30);
            publish(BigDecimal.valueOf(200), BigDecimal.valueOf(30), 30);
        }
    }

    public Offer publish(BigDecimal threshold, BigDecimal amount, int days) {
        if (threshold == null || amount == null || amount.signum() <= 0 || threshold.compareTo(amount) <= 0
                || amount.scale() > 2 || threshold.scale() > 2 || amount.scale() < 0 || threshold.scale() < 0
                || threshold.compareTo(BigDecimal.valueOf(1000000000)) > 0 || days < 1 || days > 365)
            throw invalid("门槛应大于优惠金额，有效期为 1 至 365 天");
        Offer offer = new Offer();
        offer.amount = amount;
        offer.thresholdAmount = threshold;
        offer.expiresAt = LocalDateTime.now().plusDays(days);
        db.persist(offer);
        return offer;
    }

    public void welcome(long user) {
        Offer offer = publish(BigDecimal.valueOf(20), BigDecimal.TEN, 30);
        offer.welcome = true;
        issue(user, offer);
    }

    private void issue(long user, Offer offer) {
        Voucher voucher = new Voucher();
        voucher.userId = user;
        voucher.offerId = offer.id;
        db.persist(voucher);
        notifyUser(user, null, "优惠券到账 · 满" + offer.thresholdAmount + "减" + offer.amount);
    }

    public void claim(long user, long id) {
        guard.lockUser(user);
        Offer offer = db.find(Offer.class, id);
        if (offer == null || offer.welcome || !offer.expiresAt.isAfter(LocalDateTime.now())) throw invalid("此券不可领取");
        if (!db.createQuery("from Voucher v where v.userId=:u and v.offerId=:id", Voucher.class)
                .setParameter("u", user).setParameter("id", id).getResultList().isEmpty()) throw invalid("已领取");
        issue(user, offer);
    }

    public record Coupon(Long id, Long offerId, BigDecimal thresholdAmount, BigDecimal amount,
                         LocalDateTime expiresAt, String state) {}

    public List<Coupon> coupons(long user) {
        var now = LocalDateTime.now();
        List<Coupon> result = new ArrayList<>();
        for (Object[] pair : db.createQuery("select o,v from Offer o left join Voucher v on v.offerId=o.id and v.userId=:u "
                + "where v.id is not null or (o.welcome=false and o.expiresAt>:now) order by o.amount desc,o.id desc", Object[].class)
                .setParameter("u", user).setParameter("now", now).getResultList()) {
            Offer o = (Offer)pair[0];
            Voucher v = (Voucher)pair[1];
            String state = v == null ? "可领取" : v.orderId != null ? "已使用" : o.expiresAt.isAfter(now) ? "可用" : "已过期";
            result.add(new Coupon(v == null ? null : v.id, o.id, o.thresholdAmount, o.amount, o.expiresAt, state));
        }
        return result;
    }

    public Voucher apply(Order order, Long id) {
        if (id == null) return null;
        Voucher v = db.find(Voucher.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (v == null || !v.userId.equals(order.userId) || v.orderId != null) throw invalid("优惠券不可用");
        Offer o = db.find(Offer.class, v.offerId);
        if (!o.expiresAt.isAfter(LocalDateTime.now()) || order.total.compareTo(o.thresholdAmount) < 0)
            throw invalid("优惠券已过期或未达到使用门槛");
        order.couponId = id;
        order.discount = o.amount;
        order.total = order.total.subtract(o.amount);
        return v;
    }

    public void release(Order order) {
        if (order.couponId == null) return;
        Voucher v = db.find(Voucher.class, order.couponId, LockModeType.PESSIMISTIC_WRITE);
        if (v != null && order.id.equals(v.orderId)) v.orderId = null;
    }

    public Review review(long user, long orderId, long productId, int rating, String content) {
        Order order = db.find(Order.class, orderId, LockModeType.PESSIMISTIC_WRITE);
        if (order == null || order.userId != user) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (order.status != Order.Status.已完成 || rating < 1 || rating > 5 || content == null
                || content.isBlank() || content.length() > 255) throw invalid("完成订单后可填写 1 至 5 星和 1 至 255 字评价");
        if (db.createQuery("from OrderItem i where i.orderId=:o and i.productId=:p", OrderItem.class)
                .setParameter("o", orderId).setParameter("p", productId).getResultList().isEmpty()) throw invalid("订单中没有此商品");
        if (!db.createQuery("from Review r where r.orderId=:o and r.productId=:p", Review.class)
                .setParameter("o", orderId).setParameter("p", productId).getResultList().isEmpty()) throw invalid("此商品已评价");
        Review r = new Review();
        r.orderId = orderId;
        r.productId = productId;
        r.rating = rating;
        r.content = content.strip();
        r.createdAt = LocalDateTime.now();
        db.persist(r);
        return r;
    }

    public java.util.Set<Long> reviewedProducts(long orderId) {
        return new java.util.HashSet<>(db.createQuery("select r.productId from Review r where r.orderId=:o", Long.class)
                .setParameter("o", orderId).getResultList());
    }

    public List<Review> reviews(long productId) {
        return db.createQuery("from Review r where r.productId=:p order by r.id desc", Review.class)
                .setParameter("p", productId).setMaxResults(100).getResultList();
    }
}
