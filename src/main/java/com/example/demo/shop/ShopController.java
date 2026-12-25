package com.example.demo.shop;

import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ShopController {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter FLASH_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private final ShopMapper mapper;
    private final ShopService service;
    private final FlashSaleService flashSaleService;

    public ShopController(ShopMapper mapper, ShopService service, FlashSaleService flashSaleService) {
        this.mapper = mapper;
        this.service = service;
        this.flashSaleService = flashSaleService;
    }

    @GetMapping("/")
    public String home(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Long categoryId,
                       @RequestParam(defaultValue = "1") int page, HttpSession session, Model model) {
        int safePage = Math.max(1, page);
        int size = 8;
        int total = service.countProducts(q, categoryId, true, true);
        model.addAttribute("categories", mapper.categories());
        model.addAttribute("products", service.products(q, categoryId, true, true, safePage, size));
        model.addAttribute("featured", mapper.featuredProducts());
        model.addAttribute("recommended", service.recommendForHome(optionalUserId(session)));
        model.addAttribute("hotProducts", service.popularProducts(5));
        model.addAttribute("history", recentProducts(session));
        model.addAttribute("bundles", service.bundleViews());
        Map<String, Object> flashSale = flashSaleService.activeFlashSale();
        model.addAttribute("flashSale", flashSale);
        if (flashSale != null) {
            BigDecimal regularPrice = decimal(flashSale.get("grprice"));
            BigDecimal flashPrice = decimal(flashSale.get("flashprice"));
            model.addAttribute("flashSaleSaving", regularPrice.subtract(flashPrice));
            model.addAttribute("flashSaleTimeText", flashTimeText(flashSale.get("saletime")));
            int countdownMillis = ThreadLocalRandom.current().nextInt(5 * 60 * 1000, 55 * 60 * 1000);
            model.addAttribute("flashCountdownMillis", countdownMillis);
            model.addAttribute("flashCountdownText", countdownText(countdownMillis));
        }
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("page", safePage);
        model.addAttribute("pages", Math.max(1, (int) Math.ceil(total / (double) size)));
        model.addAttribute("totalProducts", total);
        return "shop/home";
    }

    @GetMapping("/product/{id}")
    public String product(@PathVariable long id, HttpSession session, Model model, RedirectAttributes flash) {
        Map<String, Object> product = mapper.product(id);
        if (product == null) {
            flash.addFlashAttribute("notice", "没有找到这件商品。");
            return "redirect:/";
        }
        service.recordProductView(id, optionalUserId(session));
        rememberProduct(session, id);
        if (product.get("clicks") instanceof Number number) {
            product.put("clicks", number.longValue() + 1);
        }
        long categoryId = ((Number) product.get("categoryid")).longValue();
        model.addAttribute("product", product);
        model.addAttribute("categories", mapper.categories());
        model.addAttribute("recommendations", service.recommendSameCategory(categoryId, id));
        model.addAttribute("reviewSummary", mapper.productReviewSummary(id));
        model.addAttribute("reviews", mapper.productReviews(id, 5));
        return "shop/product";
    }

    @GetMapping("/innovation")
    public String innovationPage() {
        return "shop/innovation";
    }

    @PostMapping("/history/clear")
    public String clearHistory(HttpSession session) {
        session.removeAttribute("viewedProductIds");
        return "redirect:/";
    }

    @GetMapping("/register")
    public String registerPage() { return "shop/register"; }

    @PostMapping("/register")
    public String register(@RequestParam String email, @RequestParam String password,
                           @RequestParam String confirmPassword, RedirectAttributes flash) {
        String normalizedEmail = email.trim().toLowerCase();
        if (!normalizedEmail.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            flash.addFlashAttribute("notice", "请输入有效的邮箱地址。");
            return "redirect:/register";
        }
        if (password.length() < 6 || password.length() > 72) {
            flash.addFlashAttribute("notice", "密码长度应为 6 到 72 个字符。");
            return "redirect:/register";
        }
        if (!password.equals(confirmPassword)) {
            flash.addFlashAttribute("notice", "两次输入的密码不一致。");
            return "redirect:/register";
        }
        String error = service.register(normalizedEmail, password);
        if (error != null) {
            flash.addFlashAttribute("notice", error);
            return "redirect:/register";
        }
        flash.addFlashAttribute("notice", "注册成功，请登录。");
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String required, Model model) {
        if ("1".equals(required)) {
            model.addAttribute("notice", "请先登录，再继续操作；登录后会回到你刚才查看的页面。");
        }
        return "shop/login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password,
                        @RequestParam String captcha, HttpSession session, RedirectAttributes flash) {
        if (!checkCaptcha(session, "user", captcha)) {
            flash.addFlashAttribute("notice", "验证码不正确，请重新输入。");
            return "redirect:/login";
        }
        Map<String, Object> user = service.userLogin(email.trim().toLowerCase(), password);
        if (user == null) {
            flash.addFlashAttribute("notice", "邮箱或密码不正确。");
            return "redirect:/login";
        }
        session.setAttribute("userId", ((Number) user.get("id")).longValue());
        session.setAttribute("userEmail", user.get("bemail"));
        Object savedTarget = session.getAttribute("afterLoginUrl");
        session.removeAttribute("afterLoginUrl");
        if (savedTarget instanceof String target && target.startsWith("/") && !target.startsWith("//")
                && !target.contains("\r") && !target.contains("\n")) {
            return "redirect:" + target;
        }
        return "redirect:/";
    }

    @GetMapping(value = "/captcha.svg", produces = "image/svg+xml")
    @ResponseBody
    public String captcha(@RequestParam(defaultValue = "user") String type, HttpSession session) {
        int left = 1 + RANDOM.nextInt(9);
        int right = 1 + RANDOM.nextInt(9);
        boolean addition = RANDOM.nextBoolean();
        String expression = left + (addition ? " + " : " − ") + right + " = ?";
        int answer = addition ? left + right : Math.abs(left - right);
        session.setAttribute(captchaKey(type), Integer.toString(answer));
        return "<svg xmlns='http://www.w3.org/2000/svg' width='150' height='48' viewBox='0 0 150 48'>"
                + "<rect width='150' height='48' rx='8' fill='#e8eef7'/><path d='M10 38L138 8M18 8l112 31' stroke='#c6d2e2'/>"
                + "<text x='75' y='32' text-anchor='middle' font-family='Arial,sans-serif' font-size='22' font-weight='700' fill='#283b59'>"
                + expression + "</text></svg>";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    @PostMapping("/cart/add")
    public String addCart(@RequestParam long productId, @RequestParam(defaultValue = "1") int quantity,
                          HttpSession session, RedirectAttributes flash) {
        String error = service.addToCart(userId(session), productId, quantity);
        flash.addFlashAttribute("notice", error == null ? "商品已加入购物车。" : error);
        return "redirect:/cart";
    }

    @GetMapping("/cart")
    public String cart(HttpSession session, Model model) {
        List<Map<String, Object>> rows = mapper.cartRows(userId(session));
        BigDecimal total = rows.stream().map(row -> (BigDecimal) row.get("linetotal"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("items", rows);
        model.addAttribute("total", total);
        return "shop/cart";
    }

    @PostMapping("/cart/update")
    public String updateCart(@RequestParam long cartId, @RequestParam int quantity,
                             HttpSession session, RedirectAttributes flash) {
        String error = service.updateCart(userId(session), cartId, quantity);
        if (error != null) flash.addFlashAttribute("notice", error);
        return "redirect:/cart";
    }

    @PostMapping("/cart/delete")
    public String deleteCart(@RequestParam long cartId, HttpSession session) {
        mapper.deleteCartItem(cartId, userId(session));
        return "redirect:/cart";
    }

    @PostMapping("/cart/clear")
    public String clearCart(HttpSession session) {
        mapper.clearCart(userId(session));
        return "redirect:/cart";
    }

    @PostMapping("/cart/bundle/add")
    public String addBundle(@RequestParam String bundleKey, HttpSession session, RedirectAttributes flash) {
        try {
            String error = service.addBundleToCart(userId(session), bundleKey);
            flash.addFlashAttribute("notice", error == null ? "组合商品已全部加入购物车。" : error);
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("notice", ex.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/favorites/{id}/add")
    public String favorite(@PathVariable long id, HttpSession session, RedirectAttributes flash) {
        if (mapper.product(id) == null) flash.addFlashAttribute("notice", "商品不存在。");
        else mapper.addFavorite(userId(session), id);
        return "redirect:/favorites";
    }

    @GetMapping("/favorites")
    public String favorites(HttpSession session, Model model) {
        model.addAttribute("items", mapper.favorites(userId(session)));
        return "shop/favorites";
    }

    @PostMapping("/favorites/{id}/remove")
    public String removeFavorite(@PathVariable long id, HttpSession session) {
        mapper.removeFavorite(userId(session), id);
        return "redirect:/favorites";
    }

    @PostMapping("/orders/place")
    public String placeOrder(HttpSession session, RedirectAttributes flash) {
        try {
            Long orderId = service.placeOrder(userId(session));
            if (orderId == null) {
                flash.addFlashAttribute("notice", "购物车还是空的，请先添加商品。");
                return "redirect:/cart";
            }
            return "redirect:/orders/" + orderId;
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("notice", ex.getMessage());
            return "redirect:/cart";
        }
    }

    @GetMapping("/orders")
    public String orders(@RequestParam(defaultValue = "1") int page, HttpSession session, Model model) {
        int safePage = Math.max(1, page);
        int size = 8;
        int total = mapper.countUserOrders(userId(session));
        model.addAttribute("orders", mapper.userOrders(userId(session), (safePage - 1) * size, size));
        model.addAttribute("page", safePage);
        model.addAttribute("pages", Math.max(1, (int) Math.ceil(total / (double) size)));
        return "shop/orders";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable long id, HttpSession session, Model model, RedirectAttributes flash) {
        Map<String, Object> order = mapper.userOrder(id, userId(session));
        if (order == null) {
            flash.addFlashAttribute("notice", "订单不存在或无权查看。");
            return "redirect:/orders";
        }
        model.addAttribute("order", order);
        model.addAttribute("items", mapper.orderDetails(id));
        return "shop/order-detail";
    }

    @PostMapping("/orders/{id}/pay")
    public String pay(@PathVariable long id, HttpSession session, RedirectAttributes flash) {
        if (mapper.markOrderPaid(id, userId(session)) == 1) flash.addFlashAttribute("notice", "模拟支付成功，订单状态已更新。");
        else flash.addFlashAttribute("notice", "订单已经支付或不存在。");
        return "redirect:/orders/" + id;
    }

    @GetMapping("/purchases")
    public String purchases(HttpSession session, Model model) {
        model.addAttribute("items", mapper.purchasedProducts(userId(session)));
        return "shop/purchases";
    }

    @PostMapping("/reviews/save")
    public String saveReview(@RequestParam long productId, @RequestParam int rating,
                             @RequestParam String content, HttpSession session, RedirectAttributes flash) {
        String error = service.saveReview(userId(session), productId, rating, content);
        flash.addFlashAttribute("notice", error == null ? "评价已保存，感谢你的真实反馈。" : error);
        return "redirect:/purchases";
    }

    @GetMapping("/account")
    public String account() { return "shop/account"; }

    @PostMapping("/account/password")
    public String changePassword(@RequestParam String oldPassword, @RequestParam String newPassword,
                                 @RequestParam String confirmPassword, HttpSession session,
                                 RedirectAttributes flash) {
        if (newPassword.length() < 6 || newPassword.length() > 72 || !newPassword.equals(confirmPassword)) {
            flash.addFlashAttribute("notice", "请确认新密码至少 6 位，且两次输入一致。");
            return "redirect:/account";
        }
        String error = service.changePassword(userId(session), oldPassword, newPassword);
        if (error == null) {
            session.invalidate();
            flash.addFlashAttribute("notice", "密码已修改，请重新登录。");
            return "redirect:/login";
        }
        flash.addFlashAttribute("notice", error);
        return "redirect:/account";
    }

    private List<Map<String, Object>> recentProducts(HttpSession session) {
        List<Long> ids = viewedProductIds(session);
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, Map<String, Object>> rowsById = new HashMap<>();
        for (Map<String, Object> row : mapper.productsByIds(ids)) {
            rowsById.put(((Number) row.get("id")).longValue(), row);
        }
        List<Map<String, Object>> ordered = new ArrayList<>();
        for (Long id : ids) {
            Map<String, Object> row = rowsById.get(id);
            if (row != null) {
                ordered.add(row);
            }
            if (ordered.size() >= 6) {
                break;
            }
        }
        return ordered;
    }

    private static List<Long> viewedProductIds(HttpSession session) {
        List<Long> ids = new ArrayList<>();
        Object stored = session.getAttribute("viewedProductIds");
        if (stored instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Number number) {
                    ids.add(number.longValue());
                }
            }
        }
        return ids;
    }

    private static void rememberProduct(HttpSession session, long productId) {
        List<Long> ids = viewedProductIds(session);
        ids.remove(Long.valueOf(productId));
        ids.add(0, productId);
        if (ids.size() > 8) {
            ids = new ArrayList<>(ids.subList(0, 8));
        }
        session.setAttribute("viewedProductIds", ids);
    }

    private static Long optionalUserId(HttpSession session) {
        Object userId = session.getAttribute("userId");
        return userId instanceof Number number ? number.longValue() : null;
    }

    private static BigDecimal decimal(Object value) {
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(String.valueOf(value));
    }

    private static String flashTimeText(Object value) {
        LocalDateTime time = null;
        if (value instanceof Timestamp timestamp) {
            time = timestamp.toLocalDateTime();
        } else if (value instanceof LocalDateTime dateTime) {
            time = dateTime;
        } else if (value != null) {
            try {
                time = LocalDateTime.parse(value.toString().replace(' ', 'T'));
            } catch (DateTimeParseException ignored) {
                // 时间格式异常时仍然展示秒杀商品。
            }
        }
        return time == null ? "" : FLASH_TIME_FORMAT.format(time);
    }

    private static String countdownText(int totalMillis) {
        int minutes = totalMillis / 60000;
        int seconds = (totalMillis / 1000) % 60;
        int millis = totalMillis % 1000;
        return String.format("%02d:%02d.%03d", minutes, seconds, millis);
    }

    private static long userId(HttpSession session) { return ((Number) session.getAttribute("userId")).longValue(); }
    private static String captchaKey(String type) { return "captcha_" + ("admin".equals(type) ? "admin" : "user"); }
    private static boolean checkCaptcha(HttpSession session, String type, String provided) {
        Object expected = session.getAttribute(captchaKey(type));
        session.removeAttribute(captchaKey(type));
        return expected != null && expected.toString().equals(provided == null ? "" : provided.trim());
    }
}
