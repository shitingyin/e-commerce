package com.example.demo.shop;

import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 顾客端智能客服对话页；会话内容同时保存给管理员查看。 */
@Controller
public class ChatController {
    private final ShopMapper mapper;
    private final ChatService chatService;

    public ChatController(ShopMapper mapper, ChatService chatService) {
        this.mapper = mapper;
        this.chatService = chatService;
    }

    @GetMapping("/chat")
    public String chat(HttpSession session, Model model) {
        model.addAttribute("chatMessages", mapper.chatMessages(conversationKey(session)));
        return "shop/chat";
    }

    @PostMapping("/chat/send")
    public String send(@RequestParam String message, HttpSession session, RedirectAttributes flash) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            flash.addFlashAttribute("notice", "请输入你想咨询的内容。");
            return "redirect:/chat";
        }
        if (text.length() > 500) {
            flash.addFlashAttribute("notice", "单条咨询请控制在 500 个字符以内。");
            return "redirect:/chat";
        }
        Long orderId = chatService.sendMessage(conversationKey(session), optionalUserId(session), text);
        if (orderId != null) {
            flash.addFlashAttribute("notice", "AI 已创建待支付订单，请核对商品和金额后点击“模拟支付”。");
            return "redirect:/orders/" + orderId;
        }
        return "redirect:/chat";
    }

    private static String conversationKey(HttpSession session) {
        Object stored = session.getAttribute("chatKey");
        if (stored instanceof String key) {
            return key;
        }
        String key = UUID.randomUUID().toString();
        session.setAttribute("chatKey", key);
        return key;
    }

    private static Long optionalUserId(HttpSession session) {
        Object userId = session.getAttribute("userId");
        return userId instanceof Number number ? number.longValue() : null;
    }
}
