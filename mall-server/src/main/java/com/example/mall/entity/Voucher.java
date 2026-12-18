package com.example.mall.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name="shop_vouchers", uniqueConstraints=@UniqueConstraint(columnNames={"user_id","offer_id"}))
public class Voucher {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    public Long userId, offerId, orderId;
}
