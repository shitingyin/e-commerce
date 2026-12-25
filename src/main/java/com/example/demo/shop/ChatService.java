package com.example.demo.shop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** 连接 DeepSeek，为商城顾客解答问题；接口不可用时保留本地应答。 */
@Service
public class ChatService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatService.class);
    private static final int MAX_REPLY_LENGTH = 950;
    private static final List<String> STOP_PHRASES = List.of(
            "请问", "我想买", "想买", "有没有", "有哪些", "有什么", "多少钱", "什么价格",
            "价格是多少", "有货吗", "还有吗", "怎么样", "好不好", "推荐一下", "一款", "一件",
            "一个", "一些", "几款", "商品", "产品", "好物", "这个", "那个", "可以", "库存",
            "价格", "推荐", "有吗", "有货", "还有", "的", "吗", "呢", "啊", "吧", "我", "你", "还", "有"
    );

    private final ShopMapper mapper;
    private final ShopService shopService;
    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public ChatService(ShopMapper mapper, ShopService shopService,
                       @Value("${deepseek.api-key:}") String apiKey,
                       @Value("${deepseek.base-url:https://api.deepseek.com}") String baseUrl,
                       @Value("${deepseek.model:deepseek-flash}") String model) {
        this.mapper = mapper;
        this.shopService = shopService;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(45));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    @Transactional
    public Long sendMessage(String sessionKey, Long userId, String question) {
        List<Map<String, Object>> history = mapper.chatMessages(sessionKey);
        mapper.insertChatMessage(sessionKey, userId, "user", question);
        OrderReply orderReply = handleOrderRequest(question, userId);
        String reply = orderReply == null ? answer(question, userId, history) : orderReply.message();
        if (reply.length() > MAX_REPLY_LENGTH) {
            reply = reply.substring(0, MAX_REPLY_LENGTH - 3) + "...";
        }
        mapper.insertChatMessage(sessionKey, userId, "assistant", reply);
        return orderReply == null ? null : orderReply.orderId();
    }

    private OrderReply handleOrderRequest(String question, Long userId) {
        String lower = question.toLowerCase(Locale.ROOT);
        if (lower.contains("不下单") || lower.contains("不要下单") || lower.contains("取消下单")) {
            return null;
        }
        boolean explicitOrder = lower.contains("下单") || lower.contains("订购") || lower.contains("帮我买")
                || lower.contains("替我买") || lower.contains("直接买") || lower.contains("直接购买")
                || lower.contains("我要购买");
        if (!explicitOrder) {
            return null;
        }

        Map<String, Object> selected = null;
        String selectedName = null;
        for (Map<String, Object> product : mapper.products(null, null, false, false, 0, 100)) {
            Object visible = product.get("isshow");
            Object nameValue = product.get("gname");
            if (!(visible instanceof Number number) || number.intValue() != 1 || nameValue == null) {
                continue;
            }
            String name = nameValue.toString();
            if (question.contains(name) && (selectedName == null || name.length() > selectedName.length())) {
                selected = product;
                selectedName = name;
            }
        }
        if (selected == null) {
            return new OrderReply("我可以帮你创建待支付订单。请按“帮我下单 商品完整名称 数量”发送，例如：帮我下单 无线蓝牙耳机 2件。", null);
        }
        if (userId == null) {
            return new OrderReply("下单需要先登录。请先登录，再回到客服发送“帮我下单 " + selectedName + " 1件”。", null);
        }

        int quantity = parseQuantity(question, selectedName);
        if (quantity < 1 || quantity > 99) {
            return new OrderReply("每次可以购买 1 到 99 件，请重新发送商品名称和数量。", null);
        }
        long productId = number(selected.get("id"));
        try {
            Long orderId = shopService.placeDirectOrder(userId, productId, quantity);
            return new OrderReply("已为你创建待支付订单 #" + orderId + "，请核对商品、数量和金额，再点击模拟支付。", orderId);
        } catch (IllegalStateException exception) {
            return new OrderReply("暂时无法创建订单：" + exception.getMessage(), null);
        }
    }

    private static int parseQuantity(String question, String productName) {
        String remaining = question.replace(productName, " ");
        Matcher digits = Pattern.compile("(?<!\\d)(\\d{1,3})\\s*(?:件|个|台|本|套|只|双|份)").matcher(remaining);
        if (digits.find()) {
            return Integer.parseInt(digits.group(1));
        }
        Matcher chinese = Pattern.compile("([一二两三四五六七八九十]+)\\s*(?:件|个|台|本|套|只|双|份)").matcher(remaining);
        if (chinese.find()) {
            return parseChineseQuantity(chinese.group(1));
        }
        return 1;
    }

    private static int parseChineseQuantity(String value) {
        if ("十".equals(value)) return 10;
        int tenAt = value.indexOf('十');
        if (tenAt >= 0) {
            int tens = tenAt == 0 ? 1 : chineseDigit(value.charAt(0));
            int ones = tenAt == value.length() - 1 ? 0 : chineseDigit(value.charAt(tenAt + 1));
            return tens * 10 + ones;
        }
        return chineseDigit(value.charAt(0));
    }

    private static int chineseDigit(char digit) {
        return switch (digit) {
            case '一' -> 1;
            case '二', '两' -> 2;
            case '三' -> 3;
            case '四' -> 4;
            case '五' -> 5;
            case '六' -> 6;
            case '七' -> 7;
            case '八' -> 8;
            case '九' -> 9;
            default -> 0;
        };
    }

    private String answer(String question, Long userId, List<Map<String, Object>> history) {
        String fallback = buildReply(question, userId);
        if (apiKey.isBlank()) {
            return fallback;
        }

        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt()));
        int firstMessage = Math.max(0, history.size() - 8);
        for (int i = firstMessage; i < history.size(); i++) {
            Map<String, Object> item = history.get(i);
            Object sender = item.get("sender");
            Object content = item.get("content");
            if (("user".equals(sender) || "assistant".equals(sender)) && content instanceof String text) {
                messages.add(Map.of("role", sender.toString(), "content", text));
            }
        }
        messages.add(Map.of("role", "user", "content", question));

        try {
            Map response = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(Map.of("model", model, "messages", messages, "stream", false))
                    .retrieve()
                    .body(Map.class);
            if (response != null && response.get("choices") instanceof List<?> choices && !choices.isEmpty()
                    && choices.get(0) instanceof Map<?, ?> choice
                    && choice.get("message") instanceof Map<?, ?> message
                    && message.get("content") instanceof String answer && !answer.isBlank()) {
                return answer.trim();
            }
        } catch (RestClientException exception) {
            LOGGER.warn("DeepSeek request failed; using the local customer-service reply ({})",
                    exception.getClass().getSimpleName());
        }
        return fallback;
    }

    private String systemPrompt() {
        StringBuilder prompt = new StringBuilder("你是简选商城的智能客服，请用中文简洁、友善地回答。")
                .append("回答价格、库存、分类等问题时，只能依据下面的实时商品数据，不要编造；找不到时请明确说明。")
                .append("只有在系统已创建待支付订单时才可以告诉用户订单已创建，不要声称你已经替用户下单。")
                .append("商城使用模拟支付，不会真实扣款，也没有接入真实物流。")
                .append("如果用户的问题与商城无关，请礼貌地说明你主要协助处理商城咨询。\n")
                .append("当前在售商品：\n");
        int count = 0;
        for (Map<String, Object> product : mapper.products(null, null, false, false, 0, 30)) {
            if (integer(product.get("isshow")) != 1) {
                continue;
            }
            prompt.append("- ").append(product.get("gname"))
                    .append("；分类：").append(product.get("typename"))
                    .append("；售价：¥").append(money(product.get("grprice")))
                    .append("；库存：").append(integer(product.get("gstore"))).append("件");
            if (product.get("flashprice") != null) {
                prompt.append("；秒杀价：¥").append(money(product.get("flashprice")));
            }
            prompt.append("\n");
            count++;
            if (count >= 20) {
                break;
            }
        }
        if (count == 0) {
            prompt.append("当前没有可展示的在售商品。\n");
        }
        return prompt.toString();
    }

    public String buildReply(String rawQuestion, Long userId) {
        String question = rawQuestion == null ? "" : rawQuestion.trim();
        String lower = question.toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) {
            return "请告诉我你想了解的商品，例如：无线蓝牙耳机多少钱？";
        }

        String keyword = extractKeyword(question);
        String normalizedKeyword = normalizeKeyword(keyword);

        if (!normalizedKeyword.isEmpty()) {
            List<Map<String, Object>> products = mapper.products(normalizedKeyword, null, false, false, 0, 5);
            if (!products.isEmpty()) {
                return productReply(products);
            }
        }

        Map<String, Object> category = findCategory(lower, normalizedKeyword);
        if (category != null) {
            long categoryId = number(category.get("id"));
            List<Map<String, Object>> categoryProducts = mapper.recommendByCategory(categoryId, null, 4);
            if (!categoryProducts.isEmpty()) {
                StringBuilder reply = new StringBuilder("「").append(category.get("typename"))
                        .append("」分类里目前有这些在售好物：\n");
                appendProducts(reply, categoryProducts);
                reply.append("\n想了解哪一件，可以直接问我它的名称。");
                return reply.toString();
            }
            return "「" + category.get("typename") + "」分类下暂时没有在售商品。";
        }

        if (lower.contains("推荐") || lower.contains("买什么") || lower.contains("有什么")) {
            return recommendReply(userId);
        }
        if (lower.contains("谢谢") || lower.contains("感谢") || lower.contains("thanks")) {
            return "不客气！希望你挑到喜欢的商品。还想了解什么，随时问我。";
        }
        if (lower.contains("你能做什么") || lower.contains("可以问什么") || lower.contains("帮助")
                || lower.contains("怎么用") || lower.contains("你是谁") || lower.contains("介绍")) {
            return "我是简选商城的智能客服。你可以问我：某件商品多少钱、还有没有库存、属于什么品类，"
                    + "也可以让我根据你的浏览偏好推荐商品。\n例如：机械键盘多少钱？ / 有哪些家居商品？ / 给我推荐几件商品。";
        }
        if (lower.contains("订单") || lower.contains("支付") || lower.contains("付款") || lower.contains("购买记录")) {
            return "本商城使用模拟支付，不会产生真实扣款。登录后打开“购买记录”就可以查看已支付订单、"
                    + "对买过的商品进行评价；也可以在“我的订单”里查看订单状态。";
        }
        if (lower.contains("物流") || lower.contains("快递") || lower.contains("发货")) {
            return "这是课程演示商城，暂未接入真实物流。下单并模拟支付后，订单状态会记录在“我的订单”中。";
        }
        if (isGreeting(lower)) {
            return "你好！我是简选商城智能客服，可以帮你查商品价格、库存、品类，也可以按你的浏览偏好推荐商品。";
        }
        return "我暂时没有找到相关商品或答案。你可以试着问我：\n"
                + "· 无线蓝牙耳机多少钱？\n· 机械键盘还有库存吗？\n· 有哪些家居商品？\n· 给我推荐几件商品";
    }

    private String productReply(List<Map<String, Object>> products) {
        if (products.size() == 1) {
            return describeProduct(products.get(0));
        }
        StringBuilder reply = new StringBuilder("我找到了这些相关商品：\n");
        appendProducts(reply, products);
        reply.append("\n你想了解哪一件？可以继续说商品名称，我会告诉你价格、库存和品类。");
        return reply.toString();
    }

    private String describeProduct(Map<String, Object> product) {
        StringBuilder reply = new StringBuilder("「").append(product.get("gname")).append("」\n");
        BigDecimal regular = decimal(product.get("grprice"));
        Object flashValue = product.get("flashprice");
        BigDecimal current = sellingPrice(product);
        if (flashValue != null) {
            reply.append("· 秒杀价：¥").append(money(current))
                    .append("（日常价 ¥").append(money(regular)).append("）");
        } else {
            reply.append("· 现价：¥").append(money(regular));
            BigDecimal original = decimal(product.get("goprice"));
            if (original.compareTo(regular) > 0) {
                reply.append("（原价 ¥").append(money(original)).append("）");
            }
        }
        reply.append("\n· 库存：");
        int stock = integer(product.get("gstore"));
        reply.append(stock > 0 ? stock + " 件" : "暂时缺货");
        reply.append("\n· 品类：").append(product.get("typename"));
        reply.append("\n· 热度：已点击 ").append(integer(product.get("clicks"))).append(" 次");
        reply.append("\n你可以在首页搜索商品名称查看详情。");
        return reply.toString();
    }

    private void appendProducts(StringBuilder reply, List<Map<String, Object>> products) {
        int index = 1;
        for (Map<String, Object> product : products) {
            reply.append(index++).append(". ").append(product.get("gname"))
                    .append("：¥").append(money(sellingPrice(product)));
            if (product.get("flashprice") != null) {
                reply.append("（秒杀价）");
            }
            int stock = integer(product.get("gstore"));
            reply.append(stock > 0 ? "，库存 " + stock + " 件" : "，暂时缺货");
            reply.append("\n");
        }
    }

    private static BigDecimal sellingPrice(Map<String, Object> product) {
        Object flashPrice = product.get("flashprice");
        return flashPrice == null ? decimal(product.get("grprice")) : decimal(flashPrice);
    }

    private String recommendReply(Long userId) {
        List<Map<String, Object>> products = null;
        String reason = "结合当前热度和你的浏览偏好，为你推荐：\n";
        if (userId != null) {
            Long categoryId = mapper.favoriteCategoryByUser(userId);
            if (categoryId != null) {
                products = mapper.recommendByCategory(categoryId, null, 3);
            }
        }
        if (products == null || products.isEmpty()) {
            products = mapper.popularProducts(3);
        }
        if (products.isEmpty()) {
            return "暂时没有可推荐的在售商品。";
        }
        StringBuilder reply = new StringBuilder(reason);
        appendProducts(reply, products);
        return reply.toString();
    }

    private Map<String, Object> findCategory(String questionLower, String keyword) {
        String keywordLower = keyword.toLowerCase(Locale.ROOT);
        for (Map<String, Object> category : mapper.categories()) {
            String name = String.valueOf(category.get("typename"));
            String nameLower = name.toLowerCase(Locale.ROOT);
            if (questionLower.contains(nameLower)
                    || (!keywordLower.isEmpty() && (nameLower.contains(keywordLower) || keywordLower.contains(nameLower)))) {
                return category;
            }
        }
        return null;
    }

    private String extractKeyword(String question) {
        String keyword = question.replaceAll("[\\p{Punct}\\s，。！？、；：\"\"''（）()]", "").trim();
        for (String phrase : STOP_PHRASES) {
            keyword = keyword.replace(phrase, "");
        }
        return keyword.trim();
    }

    private String normalizeKeyword(String keyword) {
        String result = keyword.toLowerCase(Locale.ROOT);
        result = result.replace("充电宝", "电源").replace("水杯", "保温杯").replace("杯子", "杯");
        result = result.replace("枕头", "枕").replace("护颈枕", "护颈枕");
        return result;
    }

    private boolean isGreeting(String lower) {
        return lower.equals("你好") || lower.equals("您好") || lower.equals("嗨") || lower.equals("hi")
                || lower.equals("hello") || lower.equals("在吗") || lower.contains("你好")
                || lower.contains("您好") || lower.contains("hello");
    }

    private static String money(Object value) {
        return decimal(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static BigDecimal decimal(Object value) {
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(String.valueOf(value));
    }

    private static int integer(Object value) {
        return value instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(value));
    }

    private static long number(Object value) {
        return value instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(value));
    }

    private record OrderReply(String message, Long orderId) {
    }
}
