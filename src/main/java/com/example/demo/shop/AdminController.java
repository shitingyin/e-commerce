package com.example.demo.shop;

import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminController {
    private static final DateTimeFormatter FLASH_INPUT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
    private static final DateTimeFormatter FLASH_DISPLAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private final ShopMapper mapper;
    private final ShopService service;
    private final FlashSaleService flashSaleService;

    public AdminController(ShopMapper mapper, ShopService service, FlashSaleService flashSaleService) {
        this.mapper = mapper;
        this.service = service;
        this.flashSaleService = flashSaleService;
    }

    @GetMapping("/admin/login")
    public String loginPage() { return "admin/login"; }

    @PostMapping("/admin/login")
    public String login(@RequestParam String username, @RequestParam String password,
                        @RequestParam String captcha, HttpSession session, RedirectAttributes flash) {
        Object expected = session.getAttribute("captcha_admin");
        session.removeAttribute("captcha_admin");
        if (expected == null || !expected.toString().equals(captcha.trim())) {
            flash.addFlashAttribute("notice", "验证码不正确，请重新输入。");
            return "redirect:/admin/login";
        }
        Map<String, Object> admin = service.adminLogin(username.trim(), password);
        if (admin == null) {
            flash.addFlashAttribute("notice", "管理员账号或密码不正确。");
            return "redirect:/admin/login";
        }
        session.setAttribute("adminId", ((Number) admin.get("id")).longValue());
        session.setAttribute("adminName", admin.get("aname"));
        return "redirect:/admin";
    }

    @GetMapping("/admin")
    public String dashboard(Model model) {
        model.addAttribute("productCount", mapper.countAllProducts());
        model.addAttribute("userCount", mapper.countUsers());
        model.addAttribute("orderCount", mapper.countAllOrders());
        model.addAttribute("sales", mapper.totalSales());
        return "admin/dashboard";
    }

    @GetMapping("/admin/products")
    public String products(@RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "1") int page, Model model) {
        int safePage = Math.max(1, page);
        int size = 10;
        int total = service.countProducts(q, null, false, false);
        model.addAttribute("products", service.products(q, null, false, false, safePage, size));
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("page", safePage);
        model.addAttribute("pages", Math.max(1, (int) Math.ceil(total / (double) size)));
        return "admin/products";
    }

    @GetMapping("/admin/products/new")
    public String newProduct(Model model) {
        Map<String, Object> product = new HashMap<>();
        product.put("id", null);
        product.put("gname", "");
        product.put("goprice", null);
        product.put("grprice", null);
        product.put("gstore", 0);
        product.put("picture", null);
        product.put("categoryid", null);
        product.put("isshow", 0);
        model.addAttribute("product", product);
        model.addAttribute("categories", mapper.categories());
        return "admin/product-form";
    }

    @GetMapping("/admin/products/{id}/edit")
    public String editProduct(@PathVariable long id, Model model, RedirectAttributes flash) {
        Map<String, Object> product = mapper.product(id);
        if (product == null) {
            flash.addFlashAttribute("notice", "商品不存在。");
            return "redirect:/admin/products";
        }
        model.addAttribute("product", product);
        model.addAttribute("categories", mapper.categories());
        return "admin/product-form";
    }

    @PostMapping("/admin/products/save")
    public String saveProduct(@RequestParam(required = false) Long id,
                              @RequestParam String name,
                              @RequestParam String originalPrice,
                              @RequestParam String price,
                              @RequestParam int stock,
                              @RequestParam long categoryId,
                              @RequestParam(defaultValue = "0") int isshow,
                              @RequestParam(required = false) MultipartFile image,
                              RedirectAttributes flash) {
        try {
            if (!StringUtils.hasText(name) || name.trim().length() > 100 || stock < 0) throw new IllegalArgumentException();
            BigDecimal oldPrice = new BigDecimal(originalPrice);
            BigDecimal salePrice = new BigDecimal(price);
            if (oldPrice.signum() < 0 || salePrice.signum() < 0 || mapper.categories().stream()
                    .noneMatch(row -> ((Number) row.get("id")).longValue() == categoryId)) throw new IllegalArgumentException();
            Object oldPicture = id == null ? null : mapper.product(id).get("picture");
            String picture = oldPicture == null ? null : oldPicture.toString();
            if (image != null && !image.isEmpty()) picture = saveImage(image);
            Map<String, Object> product = new HashMap<>();
            if (id != null) product.put("id", id);
            product.put("gname", name.trim());
            product.put("goprice", oldPrice);
            product.put("grprice", salePrice);
            product.put("gstore", stock);
            product.put("gpicture", picture);
            product.put("isshow", isshow == 1 ? 1 : 0);
            product.put("categoryId", categoryId);
            if (id == null) mapper.insertProduct(product); else mapper.updateProduct(product);
            flash.addFlashAttribute("notice", "商品已保存。");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("notice", "请检查商品名称、价格、库存和分类。");
            return id == null ? "redirect:/admin/products/new" : "redirect:/admin/products/" + id + "/edit";
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            flash.addFlashAttribute("notice", "商品没有保存成功，请检查分类是否仍然存在，然后重试。");
            return id == null ? "redirect:/admin/products/new" : "redirect:/admin/products/" + id + "/edit";
        } catch (IOException ex) {
            flash.addFlashAttribute("notice", "图片保存失败，请换一张 JPG、PNG、GIF 或 WebP 图片。 ");
            return id == null ? "redirect:/admin/products/new" : "redirect:/admin/products/" + id + "/edit";
        }
        return "redirect:/admin/products";
    }

    @PostMapping("/admin/products/{id}/delete")
    public String deleteProduct(@PathVariable long id, RedirectAttributes flash) {
        if (mapper.countOrderDetailsForProduct(id) > 0) flash.addFlashAttribute("notice", "该商品已有订单记录，不能删除。可将库存设为 0。 ");
        else {
            mapper.deleteProduct(id);
            flash.addFlashAttribute("notice", "商品已删除。");
        }
        return "redirect:/admin/products";
    }

    @GetMapping("/admin/categories")
    public String categories(Model model) {
        model.addAttribute("categories", mapper.categories());
        return "admin/categories";
    }

    @PostMapping("/admin/categories/save")
    public String saveCategory(@RequestParam(required = false) Long id, @RequestParam String name,
                               RedirectAttributes flash) {
        if (!StringUtils.hasText(name) || name.trim().length() > 50) {
            flash.addFlashAttribute("notice", "分类名称不能为空，且最多 50 个字符。");
        } else if (id == null) {
            mapper.insertCategory(name.trim());
            flash.addFlashAttribute("notice", "分类已添加。");
        } else {
            mapper.updateCategory(id, name.trim());
            flash.addFlashAttribute("notice", "分类已更新。");
        }
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}/delete")
    public String deleteCategory(@PathVariable long id, RedirectAttributes flash) {
        if (mapper.countGoodsInCategory(id) > 0) flash.addFlashAttribute("notice", "该分类下还有商品，请先调整商品分类或删除商品。");
        else {
            mapper.deleteCategory(id);
            flash.addFlashAttribute("notice", "分类已删除。");
        }
        return "redirect:/admin/categories";
    }

    @GetMapping("/admin/orders")
    public String orders(@RequestParam(defaultValue = "1") int page, Model model) {
        int safePage = Math.max(1, page);
        int size = 12;
        int total = mapper.countAllOrders();
        model.addAttribute("orders", mapper.allOrders((safePage - 1) * size, size));
        model.addAttribute("page", safePage);
        model.addAttribute("pages", Math.max(1, (int) Math.ceil(total / (double) size)));
        return "admin/orders";
    }

    @GetMapping("/admin/orders/{id}")
    public String order(@PathVariable long id, Model model, RedirectAttributes flash) {
        Map<String, Object> order = mapper.adminOrder(id);
        if (order == null) {
            flash.addFlashAttribute("notice", "订单不存在。");
            return "redirect:/admin/orders";
        }
        model.addAttribute("order", order);
        model.addAttribute("items", mapper.orderDetails(id));
        model.addAttribute("adminView", true);
        return "shop/order-detail";
    }

    @GetMapping("/admin/stats")
    public String stats(Model model) {
        List<Map<String, Object>> monthly = mapper.monthlySales();
        model.addAttribute("monthly", monthly);
        model.addAttribute("categorySales", mapper.categorySales());
        return "admin/stats";
    }

    @GetMapping("/admin/chat")
    public String chatList(Model model) {
        model.addAttribute("conversations", mapper.chatConversations());
        return "admin/chat";
    }

    @GetMapping("/admin/chat/{sessionKey}")
    public String chatDetail(@PathVariable String sessionKey, Model model, RedirectAttributes flash) {
        List<Map<String, Object>> messages = mapper.chatMessages(sessionKey);
        if (messages.isEmpty()) {
            flash.addFlashAttribute("notice", "没有找到这段客服对话。");
            return "redirect:/admin/chat";
        }
        model.addAttribute("chatKey", sessionKey);
        model.addAttribute("chatOwner", mapper.chatOwner(sessionKey));
        model.addAttribute("messages", messages);
        return "admin/chat-detail";
    }

    @GetMapping("/admin/flash-sale")
    public String flashSalePage(Model model) {
        Map<String, Object> flashSale = flashSaleService.activeFlashSale();
        model.addAttribute("flashSale", flashSale);
        model.addAttribute("flashProducts", flashSaleService.candidates());
        LocalDateTime inputTime = flashSale == null ? null : toLocalDateTime(flashSale.get("saletime"));
        if (inputTime == null) {
            inputTime = LocalDateTime.now().plusHours(1).withSecond(0).withNano(0);
        }
        model.addAttribute("flashSaleTimeInput", FLASH_INPUT_FORMAT.format(inputTime));
        model.addAttribute("flashSaleTimeText", flashSale == null ? "" : FLASH_DISPLAY_FORMAT.format(inputTime));
        return "admin/flash-sale";
    }

    @PostMapping("/admin/flash-sale/manual")
    public String saveFlashSale(@RequestParam(required = false) Long productId,
                                @RequestParam(required = false) String flashPrice,
                                @RequestParam String saleTime, RedirectAttributes flash) {
        LocalDateTime time = parseFlashTime(saleTime);
        if (time == null) {
            flash.addFlashAttribute("notice", "秒杀时间格式不正确，请重新选择。");
            return "redirect:/admin/flash-sale";
        }
        String error = flashSaleService.saveManual(productId, flashPrice, time);
        flash.addFlashAttribute("notice", error == null ? "指定商品秒杀已设置。" : error);
        return "redirect:/admin/flash-sale";
    }

    @PostMapping("/admin/flash-sale/random")
    public String randomFlashSale(@RequestParam String saleTime, RedirectAttributes flash) {
        LocalDateTime time = parseFlashTime(saleTime);
        if (time == null) {
            flash.addFlashAttribute("notice", "秒杀时间格式不正确，请重新选择。");
            return "redirect:/admin/flash-sale";
        }
        String error = flashSaleService.saveRandom(time);
        flash.addFlashAttribute("notice", error == null ? "随机秒杀已设置，秒杀价为当前售价的 85 折。" : error);
        return "redirect:/admin/flash-sale";
    }

    @PostMapping("/admin/flash-sale/cancel")
    public String cancelFlashSale(RedirectAttributes flash) {
        flashSaleService.cancel();
        flash.addFlashAttribute("notice", "当前秒杀已取消，商品已回到商城。");
        return "redirect:/admin/flash-sale";
    }

    @PostMapping("/admin/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/admin/login";
    }

    private static LocalDateTime parseFlashTime(String value) {
        if (value == null || value.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value != null) {
            try {
                return LocalDateTime.parse(value.toString().replace(' ', 'T'));
            } catch (DateTimeParseException ex) {
                return null;
            }
        }
        return null;
    }



    private static String saveImage(MultipartFile image) throws IOException {
        String extension = StringUtils.getFilenameExtension(image.getOriginalFilename());
        if (extension == null || !List.of("jpg", "jpeg", "png", "gif", "webp").contains(extension.toLowerCase())) {
            throw new IOException("Unsupported image type");
        }
        Path folder = Path.of("uploads").toAbsolutePath().normalize();
        Files.createDirectories(folder);
        String filename = UUID.randomUUID() + "." + extension.toLowerCase();
        image.transferTo(folder.resolve(filename));
        return "/uploads/" + filename;
    }
}
