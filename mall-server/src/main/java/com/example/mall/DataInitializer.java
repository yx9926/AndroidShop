package com.example.mall;

import java.math.BigDecimal;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "mall.seed", havingValue = "true")
public class DataInitializer implements CommandLineRunner {
    private final UserRepository users;
    private final ProductRepository products;

    public DataInitializer(UserRepository users, ProductRepository products) {
        this.users = users;
        this.products = products;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() == 0) {
            User user = new User();
            user.username = "admin";
            user.passwordHash = new BCryptPasswordEncoder().encode("123456");
            users.save(user);
        }
        if (products.count() != 0) return;
        add("数码", "无线蓝牙耳机", "129", "169", "headphones", "轻巧入耳，适合通勤", 85, 103);
        add("数码", "便携充电宝", "89", "109", "battery", "一万毫安时，双口输出", 83, 130);
        add("数码", "静音无线鼠标", "59", "79", "mouse", "静音按键，适合自习室", 81, 157);
        add("数码", "机械键盘", "199", "259", "keyboard", "紧凑布局，可调背光", 79, 184);
        add("服饰", "纯棉短袖", "49", "69", "shirt", "亲肤透气，宽松版型", 77, 211);
        add("服饰", "轻薄防晒衣", "89", "129", "jacket", "连帽设计，便携易收纳", 75, 238);
        add("服饰", "运动休闲鞋", "159", "199", "shoe", "透气网面，柔软鞋底", 73, 265);
        add("服饰", "帆布托特包", "39", "59", "bag", "加厚帆布，内置小口袋", 71, 292);
        add("零食", "每日坚果", "29.9", "39", "nuts", "七袋独立装，原味烘焙", 69, 319);
        add("零食", "黑巧克力", "19.9", "26", "chocolate", "可可含量七成，微苦回甘", 67, 346);
        add("零食", "海盐苏打饼干", "12.8", "16", "biscuit", "酥脆薄片，淡淡咸香", 65, 373);
        add("零食", "芒果干", "15.9", "21", "mango", "厚切果肉，酸甜有嚼劲", 63, 400);
        add("日用", "不锈钢保温杯", "69", "89", "cup", "五百毫升，旋盖防漏", 61, 427);
        add("日用", "原生木浆抽纸", "24.9", "32", "tissue", "三层柔韧，六包家庭装", 59, 454);
        add("日用", "纯棉毛巾", "16.9", "22", "towel", "柔软吸水，细密包边", 57, 481);
        add("日用", "折叠晴雨伞", "35", "49", "umbrella", "三折伞骨，晴雨两用", 55, 508);
    }

    private void add(String category, String name, String price, String original, String cover,
                     String description, int stock, int sales) {
        Product p = new Product();
        p.category = category;
        p.name = name;
        p.price = new BigDecimal(price);
        p.originalPrice = new BigDecimal(original);
        p.cover = cover;
        p.description = description;
        p.stock = stock;
        p.sales = sales;
        products.save(p);
    }
}
