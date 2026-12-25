package com.example.demo.shop;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        if (uri.equals("/admin") || uri.startsWith("/admin/")) {
            if (uri.equals("/admin/login")) return true;
            if (request.getSession().getAttribute("adminId") == null) {
                response.sendRedirect("/admin/login");
                return false;
            }
        } else if (uri.startsWith("/cart/") || uri.equals("/cart")
                || uri.startsWith("/favorites") || uri.startsWith("/orders")
                || uri.startsWith("/purchases") || uri.startsWith("/reviews")
                || uri.startsWith("/account")) {
            if (request.getSession().getAttribute("userId") == null) {
                request.getSession().setAttribute("afterLoginUrl", returnTarget(request, uri));
                response.sendRedirect("/login?required=1");
                return false;
            }
        }
        return true;
    }

    private static String returnTarget(HttpServletRequest request, String uri) {
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            if (uri.matches("/orders/\\d+/pay")) {
                return uri.substring(0, uri.length() - "/pay".length());
            }
            if (uri.startsWith("/cart/")) return "/cart";
            if (uri.startsWith("/favorites")) return "/favorites";
            if (uri.startsWith("/reviews")) return "/purchases";
            if (uri.startsWith("/account")) return "/account";
            return "/";
        }
        String query = request.getQueryString();
        return query == null || query.isBlank() ? uri : uri + "?" + query;
    }
}
