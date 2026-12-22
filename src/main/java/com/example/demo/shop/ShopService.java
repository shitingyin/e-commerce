package com.example.demo.shop;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopService {
    private final ShopMapper mapper;

    public ShopService(ShopMapper mapper) {
        this.mapper = mapper;
    }

    public List<Map<String, Object>> products(String q, Long categoryId, boolean availableOnly, int page, int size) {
        return mapper.products(q, categoryId, availableOnly, (page - 1) * size, size);
    }

    public int countProducts(String q, Long categoryId, boolean availableOnly) {
        return mapper.countProducts(q, categoryId, availableOnly);
    }

    public Map<String, Object> userLogin(String email, String password) {
        Map<String, Object> user = mapper.userByEmail(email);
        if (user == null || !PasswordUtil.matches(password, String.valueOf(user.get("bpwd")))) return null;
        return user;
    }

    public Map<String, Object> adminLogin(String name, String password) {
        Map<String, Object> admin = mapper.adminByName(name);
        if (admin == null || !PasswordUtil.matches(password, String.valueOf(admin.get("apwd")))) return null;
        return admin;
    }

    @Transactional
    public String register(String email, String password) {
        if (mapper.userByEmail(email) != null) return "这个邮箱已经注册过了。";
        Map<String, Object> row = new HashMap<>();
        row.put("email", email);
        row.put("password", PasswordUtil.encode(password));
        mapper.insertUser(row);
        return null;
    }

    @Transactional
    public String addToCart(long userId, long productId, int quantity) {
        if (quantity < 1 || quantity > 99) return "数量请输入 1 到 99。";
        Map<String, Object> product = mapper.productForCart(productId);
        if (product == null) return "商品不存在。";
        int stock = integer(product.get("gstore"));
        Map<String, Object> existing = mapper.cartItem(userId, productId);
        int already = existing == null ? 0 : integer(existing.get("shoppingnum"));
        if (stock < already + quantity) return "库存不足，当前库存是 " + stock + "。";
        mapper.addCart(userId, productId, quantity);
        return null;
    }

    @Transactional
    public String updateCart(long userId, long cartId, int quantity) {
        if (quantity < 1) {
            mapper.deleteCartItem(cartId, userId);
            return null;
        }
        Map<String, Object> row = mapper.cartRows(userId).stream()
                .filter(item -> number(item.get("cartId")) == cartId).findFirst().orElse(null);
        if (row == null) return "购物车商品不存在。";
        if (quantity > integer(row.get("gstore"))) return "商品库存不足。";
        mapper.updateCartQuantity(cartId, userId, quantity);
        return null;
    }

    @Transactional
    public Long placeOrder(long userId) {
        List<Map<String, Object>> rows = mapper.cartRows(userId);
        if (rows.isEmpty()) return null;
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            int quantity = integer(row.get("shoppingnum"));
            if (quantity > integer(row.get("gstore"))) throw new IllegalStateException("商品库存不足，请先修改购物车数量。");
            total = total.add(decimal(row.get("grprice")).multiply(BigDecimal.valueOf(quantity)));
        }
        Map<String, Object> order = new HashMap<>();
        order.put("userId", userId);
        order.put("amount", total);
        mapper.insertOrder(order);
        long orderId = number(order.get("id"));
        for (Map<String, Object> row : rows) {
            long productId = number(row.get("productId"));
            int quantity = integer(row.get("shoppingnum"));
            BigDecimal price = decimal(row.get("grprice"));
            if (mapper.reduceStock(productId, quantity) != 1) throw new IllegalStateException("库存刚刚发生变化，请返回购物车重试。");
            mapper.insertOrderDetail(orderId, productId, quantity, price);
        }
        mapper.clearCart(userId);
        return orderId;
    }

    @Transactional
    public String changePassword(long userId, String oldPassword, String newPassword) {
        Map<String, Object> user = mapper.userById(userId);
        if (user == null) return "账户不存在，请重新登录。";
        Map<String, Object> withPassword = mapper.userByEmail(String.valueOf(user.get("bemail")));
        if (!PasswordUtil.matches(oldPassword, String.valueOf(withPassword.get("bpwd")))) return "当前密码不正确。";
        mapper.updateUserPassword(userId, PasswordUtil.encode(newPassword));
        return null;
    }

    private static int integer(Object value) { return value instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(value)); }
    private static long number(Object value) { return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value)); }
    private static BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(value)); }
}
