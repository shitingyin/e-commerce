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
                response.sendRedirect("/login?required=1");
                return false;
            }
        }
        return true;
    }
}
