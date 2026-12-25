package com.example.demo.shop;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopService {
    private static final List<Bundle> BUNDLES = List.of(
            new Bundle("study", "高效学习组合", "键盘、台灯和文具一次备齐",
                    List.of("机械键盘", "护眼台灯", "精装笔记本", "中性笔套装")),
            new Bundle("cozy", "居家舒适组合", "把日常的小确幸一次带回家",
                    List.of("香薰加湿器", "记忆棉护颈枕", "陶瓷马克杯")),
            new Bundle("commute", "通勤数码组合", "出门在外的数码三件套",
                    List.of("无线蓝牙耳机", "便携移动电源", "智能运动手环"))
    );

    private final ShopMapper mapper;

    public ShopService(ShopMapper mapper) {
        this.mapper = mapper;
    }

    public List<Map<String, Object>> products(String q, Long categoryId, boolean availableOnly,
                                             boolean excludeFlash, int page, int size) {
        return mapper.products(q, categoryId, availableOnly, excludeFlash, (page - 1) * size, size);
    }

    public int countProducts(String q, Long categoryId, boolean availableOnly, boolean excludeFlash) {
        return mapper.countProducts(q, categoryId, availableOnly, excludeFlash);
    }

    /** 记录一次商品详情页访问：同时累加全站热度和登录用户的品类偏好。 */
    @Transactional
    public void recordProductView(long productId, Long userId) {
        mapper.recordProductClick(productId);
        if (userId != null) {
            mapper.recordUserProductClick(userId, productId);
        }
    }

    /** 商品详情页的“猜你喜欢”：同品类、在售且点击热度更高的商品。 */
    public List<Map<String, Object>> recommendSameCategory(long categoryId, long currentProductId) {
        return mapper.recommendByCategory(categoryId, currentProductId, 4);
    }

    /** 首页“猜你喜欢”：优先使用用户最常浏览品类的商品，新用户或无偏好时回退到近期上新。 */
    public List<Map<String, Object>> recommendForHome(Long userId) {
        if (userId != null) {
            Long favoriteCategoryId = mapper.favoriteCategoryByUser(userId);
            if (favoriteCategoryId != null) {
                List<Map<String, Object>> rows = mapper.recommendByCategory(favoriteCategoryId, null, 4);
                if (!rows.isEmpty()) {
                    return rows;
                }
            }
        }
        return mapper.products(null, null, true, true, 0, 4);
    }

    public List<Map<String, Object>> popularProducts(int limit) {
        return mapper.popularProducts(limit);
    }

    /** 购买记录与评价：只有已支付订单中购买过该商品的用户才能评价。 */
    @Transactional
    public String saveReview(long userId, long productId, int rating, String content) {
        String text = content == null ? "" : content.trim();
        if (rating < 1 || rating > 5) {
            return "请选择 1 到 5 星评分。";
        }
        if (text.isEmpty() || text.length() > 300) {
            return "评价内容请控制在 1 到 300 个字符。";
        }
        if (mapper.countPaidPurchase(userId, productId) == 0) {
            return "只能评价自己已购买并支付过的商品。";
        }
        mapper.saveReview(userId, productId, rating, text);
        return null;
    }

    /** 首页“场景组合购”的展示数据。 */
    public List<Map<String, Object>> bundleViews() {
        List<Map<String, Object>> views = new ArrayList<>();
        for (Bundle bundle : BUNDLES) {
            List<Map<String, Object>> items = new ArrayList<>();
            BigDecimal originalTotal = BigDecimal.ZERO;
            BigDecimal saleTotal = BigDecimal.ZERO;
            boolean complete = true;
            for (String productName : bundle.productNames()) {
                Map<String, Object> product = mapper.productByName(productName);
                if (product == null) {
                    complete = false;
                    break;
                }
                items.add(product);
                originalTotal = originalTotal.add(decimal(product.get("goprice")));
                saleTotal = saleTotal.add(decimal(product.get("grprice")));
            }
            if (!complete) {
                continue;
            }
            Map<String, Object> view = new HashMap<>();
            view.put("key", bundle.key());
            view.put("title", bundle.title());
            view.put("subtitle", bundle.subtitle());
            view.put("items", items);
            view.put("originalTotal", originalTotal);
            view.put("saleTotal", saleTotal);
            view.put("savings", originalTotal.subtract(saleTotal));
            views.add(view);
        }
        return views;
    }

    /** 一键把整套场景商品加入购物车；任一商品库存不足时整单回滚。 */
    @Transactional
    public String addBundleToCart(long userId, String bundleKey) {
        Bundle bundle = BUNDLES.stream().filter(item -> item.key().equals(bundleKey)).findFirst().orElse(null);
        if (bundle == null) {
            return "没有找到这个场景组合。";
        }
        for (String productName : bundle.productNames()) {
            Map<String, Object> product = mapper.productByName(productName);
            if (product == null) {
                throw new IllegalStateException("组合中的商品「" + productName + "」暂时不存在。");
            }
            String error = addToCart(userId, number(product.get("id")), 1);
            if (error != null) {
                throw new IllegalStateException(error);
            }
        }
        return null;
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
                .filter(item -> number(item.get("cartid")) == cartId).findFirst().orElse(null);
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
            long productId = number(row.get("productid"));
            int quantity = integer(row.get("shoppingnum"));
            BigDecimal price = decimal(row.get("grprice"));
            if (mapper.reduceStock(productId, quantity) != 1) throw new IllegalStateException("库存刚刚发生变化，请返回购物车重试。");
            mapper.insertOrderDetail(orderId, productId, quantity, price);
        }
        mapper.clearCart(userId);
        return orderId;
    }

    @Transactional
    public Long placeDirectOrder(long userId, long productId, int quantity) {
        if (quantity < 1 || quantity > 99) {
            throw new IllegalStateException("下单数量必须在 1 到 99 件之间。");
        }
        Map<String, Object> product = mapper.productForCart(productId);
        if (product == null || integer(product.get("isshow")) != 1) {
            throw new IllegalStateException("这件商品当前不可购买，请重新选择在售商品。");
        }
        if (integer(product.get("gstore")) < quantity) {
            throw new IllegalStateException("库存不足，当前最多可购买 " + integer(product.get("gstore")) + " 件。");
        }

        BigDecimal unitPrice = decimal(product.get("grprice"));
        if (mapper.reduceStock(productId, quantity) != 1) {
            throw new IllegalStateException("库存刚刚发生变化，请稍后重试。");
        }
        Map<String, Object> order = new HashMap<>();
        order.put("userId", userId);
        order.put("amount", unitPrice.multiply(BigDecimal.valueOf(quantity)));
        mapper.insertOrder(order);
        long orderId = number(order.get("id"));
        mapper.insertOrderDetail(orderId, productId, quantity, unitPrice);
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

    private record Bundle(String key, String title, String subtitle, List<String> productNames) {
    }

    private static int integer(Object value) { return value instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(value)); }
    private static long number(Object value) { return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value)); }
    private static BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(value)); }
}
