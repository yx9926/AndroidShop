package com.example.mall.controller;

import com.example.mall.common.Result;
import com.example.mall.service.MemberService;
import com.example.mall.service.OrderService;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api")
public class MemberController {
    private final MemberService members;
    private final OrderService orders;
    public MemberController(MemberService members, OrderService orders) {
        this.members = members;
        this.orders = orders;
    }

    @GetMapping("/member/coupons")
    public Result<?> coupons(@RequestAttribute long userId) { return Result.ok(members.coupons(userId)); }

    @PostMapping("/member/coupons/{id}")
    public Result<?> claim(@RequestAttribute long userId, @PathVariable long id) {
        members.claim(userId, id);
        return Result.ok(members.coupons(userId));
    }

    @PostMapping("/admin/coupons")
    public Result<?> publish(@RequestParam BigDecimal threshold, @RequestParam BigDecimal amount, @RequestParam int days) {
        return Result.ok(members.publish(threshold, amount, days));
    }

    @GetMapping("/member/messages")
    public Result<?> messages(@RequestAttribute long userId) { return Result.ok(members.messages(userId)); }

    @PostMapping("/member/messages/read")
    public Result<?> read(@RequestAttribute long userId) {
        members.markRead(userId);
        return Result.ok(null);
    }

    @PostMapping("/orders/{id}/refund")
    public Result<?> refund(@RequestAttribute long userId, @PathVariable long id, @RequestParam String reason) {
        return Result.ok(orders.refund(userId, id, reason));
    }

    @PostMapping("/admin/orders/{id}/refund")
    public Result<?> audit(@PathVariable long id, @RequestParam boolean approve) {
        return Result.ok(orders.audit(id, approve));
    }

    @PostMapping("/orders/{id}/reviews")
    public Result<?> review(@RequestAttribute long userId, @PathVariable long id, @RequestParam long productId,
                            @RequestParam int rating, @RequestParam String content) {
        return Result.ok(members.review(userId, id, productId, rating, content));
    }

    @GetMapping("/products/{id}/reviews")
    public Result<?> reviews(@PathVariable long id) { return Result.ok(members.reviews(id)); }
}
