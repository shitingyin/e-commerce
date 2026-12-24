package com.example.demo.shop;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 首次运行时填入便于演示的管理员、分类和商品；重复启动不会重复插入。 */
@Configuration
public class DataInitializer {
    @Bean
    ApplicationRunner initializeDemoData(ShopMapper mapper) {
        return args -> {
            if (mapper.adminByName("admin") == null) {
                mapper.insertAdmin("admin", PasswordUtil.encode("admin123"));
            }
            List<Map<String, Object>> categories = mapper.categories();
            if (categories.isEmpty()) {
                mapper.insertCategory("数码电子");
                mapper.insertCategory("家居生活");
                mapper.insertCategory("图书文具");
                categories = mapper.categories();
            }
            if (mapper.countProducts(null, null, false, false) == 0 && !categories.isEmpty()) {
                long firstCategory = ((Number) categories.get(0).get("id")).longValue();
                long secondCategory = categories.size() > 1 ? ((Number) categories.get(1).get("id")).longValue() : firstCategory;
                addProduct(mapper, "无线蓝牙耳机", "299.00", "199.00", 30, firstCategory, 1);
                addProduct(mapper, "便携保温杯", "89.00", "59.00", 45, secondCategory, 0);
                addProduct(mapper, "桌面收纳架", "129.00", "79.00", 22, secondCategory, 1);
            }
        };
    }

    private static void addProduct(ShopMapper mapper, String name, String oldPrice, String price,
                                   int stock, long categoryId, int isShow) {
        Map<String, Object> product = new HashMap<>();
        product.put("gname", name);
        product.put("goprice", new BigDecimal(oldPrice));
        product.put("grprice", new BigDecimal(price));
        product.put("gstore", stock);
        product.put("gpicture", null);
        product.put("isshow", isShow);
        product.put("categoryId", categoryId);
        mapper.insertProduct(product);
    }
}
