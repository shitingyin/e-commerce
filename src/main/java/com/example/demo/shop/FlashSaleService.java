package com.example.demo.shop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 限时秒杀管理：同一时间只保留一个秒杀商品。 */
@Service
public class FlashSaleService {
    private static final BigDecimal FLASH_DISCOUNT = new BigDecimal("0.85");

    private final ShopMapper mapper;

    public FlashSaleService(ShopMapper mapper) {
        this.mapper = mapper;
    }

    public Map<String, Object> activeFlashSale() {
        return mapper.activeFlashSale();
    }

    public List<Map<String, Object>> candidates() {
        return mapper.flashSaleCandidates();
    }

    @Transactional
    public String saveManual(Long productId, String flashPriceInput, LocalDateTime saleTime) {
        if (productId == null) {
            return "请选择要参加秒杀的商品。";
        }
        Map<String, Object> product = mapper.productForCart(productId);
        if (product == null) {
            return "选中的商品不存在。";
        }
        if (integer(product.get("gstore")) <= 0) {
            return "该商品暂时缺货，不能设置秒杀。";
        }
        BigDecimal regularPrice = decimal(product.get("grprice"));
        BigDecimal flashPrice = parsePrice(flashPriceInput, regularPrice);
        if (flashPrice == null) {
            return "秒杀价格式不正确，请输入大于 0 的数字。";
        }
        flashPrice = flashPrice.setScale(2, RoundingMode.HALF_UP);
        if (flashPrice.signum() <= 0) {
            return "秒杀价四舍五入到分后必须大于 0。";
        }
        if (flashPrice.compareTo(regularPrice) >= 0) {
            return "秒杀价应低于商品当前售价 ¥" + regularPrice.setScale(2, RoundingMode.HALF_UP);
        }
        replaceFlashSale(productId, flashPrice, saleTime);
        return null;
    }

    @Transactional
    public String saveRandom(LocalDateTime saleTime) {
        List<Map<String, Object>> candidates = mapper.flashSaleCandidates();
        List<Map<String, Object>> available = new ArrayList<>();
        for (Map<String, Object> product : candidates) {
            if (integer(product.get("gstore")) > 0) {
                available.add(product);
            }
        }
        if (available.isEmpty()) {
            return "当前没有可参加秒杀的在售商品。";
        }

        Map<String, Object> current = mapper.activeFlashSale();
        long currentProductId = current == null ? -1 : number(current.get("productid"));
        List<Map<String, Object>> preferred = new ArrayList<>();
        for (Map<String, Object> product : available) {
            if (number(product.get("id")) != currentProductId) {
                preferred.add(product);
            }
        }
        List<Map<String, Object>> pool = preferred.isEmpty() ? available : preferred;
        Map<String, Object> chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        BigDecimal regularPrice = decimal(chosen.get("grprice"));
        BigDecimal flashPrice = regularPrice.multiply(FLASH_DISCOUNT).setScale(2, RoundingMode.HALF_UP);
        if (flashPrice.signum() <= 0) {
            return "该商品价格过低，无法生成秒杀价。";
        }
        replaceFlashSale(number(chosen.get("id")), flashPrice, saleTime);
        return null;
    }

    @Transactional
    public void cancel() {
        mapper.clearFlashSale();
    }

    private void replaceFlashSale(long productId, BigDecimal flashPrice, LocalDateTime saleTime) {
        LocalDateTime time = saleTime == null ? LocalDateTime.now() : saleTime;
        mapper.clearFlashSale();
        mapper.insertFlashSale(productId, flashPrice, Timestamp.valueOf(time));
    }

    private static BigDecimal parsePrice(String input, BigDecimal regularPrice) {
        if (input == null || input.isBlank()) {
            return regularPrice.multiply(FLASH_DISCOUNT).setScale(2, RoundingMode.HALF_UP);
        }
        try {
            BigDecimal price = new BigDecimal(input.trim());
            return price.signum() > 0 ? price : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static int integer(Object value) {
        return value instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(value));
    }

    private static long number(Object value) {
        return value instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(value));
    }

    private static BigDecimal decimal(Object value) {
        return value instanceof BigDecimal decimal ? decimal : new BigDecimal(String.valueOf(value));
    }
}
