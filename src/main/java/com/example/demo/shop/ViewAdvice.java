package com.example.demo.shop;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class ViewAdvice {
    private final ShopMapper mapper;

    public ViewAdvice(ShopMapper mapper) {
        this.mapper = mapper;
    }

    @ModelAttribute("userEmail")
    public Object userEmail(HttpSession session) {
        return session.getAttribute("userEmail");
    }

    @ModelAttribute("adminName")
    public Object adminName(HttpSession session) {
        return session.getAttribute("adminName");
    }

    @ModelAttribute("activeMenu")
    public String activeMenu(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri.startsWith("/admin/products")) return "products";
        if (uri.startsWith("/admin/flash-sale")) return "flash";
        if (uri.startsWith("/admin/categories")) return "categories";
        if (uri.startsWith("/admin/orders")) return "orders";
        if (uri.startsWith("/admin/chat")) return "chat";
        if (uri.startsWith("/admin/stats")) return "stats";
        return "home";
    }

    @ModelAttribute("cartCount")
    public int cartCount(HttpSession session) {
        Object userId = session.getAttribute("userId");
        if (!(userId instanceof Number number)) return 0;
        return mapper.cartRows(number.longValue()).stream()
                .mapToInt(row -> ((Number) row.get("shoppingnum")).intValue()).sum();
    }
}
