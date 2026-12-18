package com.example.demodatn.service.donhang;

import com.example.demodatn.dto.donhang.CartItemDto;
import com.example.demodatn.entity.sanpham.ProductVariant;
import com.example.demodatn.repository.donhang.PosHeldItemRepository;
import com.example.demodatn.repository.sanpham.ProductVariantRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Service xử lý logic nghiệp vụ cho PosStockReservationService
@Slf4j
@Service
@RequiredArgsConstructor
public class PosStockReservationService implements HttpSessionListener {

    private final PosHeldItemRepository heldItems;
    private final ProductVariantRepository variants;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PricingService pricingService;

    /**
     * Tracks POS session carts that are not currently persisted inside a PosHeldOrder
     * (i.e. when session attribute "posLoadedHold" == null).
     * Key: HttpSession ID -> Map<VariantId, Quantity>.
     */
    private final Map<String, Map<Integer, Integer>> standaloneSessionCarts = new ConcurrentHashMap<>();
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    // Xử lý chức năng now
    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    // Đồng bộ dữ liệu session
    @SuppressWarnings("unchecked")
    public void syncSession(HttpSession session) {
        if (session == null) return;
        String sessionId = session.getId();
        Long loadedHoldId = (Long) session.getAttribute("posLoadedHold");
        if (loadedHoldId != null) {
            // Persisted in pos_held_items via syncLoadedHold; avoid double-counting
            standaloneSessionCarts.remove(sessionId);
            return;
        }
        Object rawCart = session.getAttribute("posCart");
        if (!(rawCart instanceof List<?> list) || list.isEmpty()) {
            standaloneSessionCarts.remove(sessionId);
            return;
        }
        Map<Integer, Integer> snapshot = new HashMap<>();
        for (Object obj : list) {
            if (obj instanceof CartItemDto item && item.getVariantId() != null && item.getQuantity() != null && item.getQuantity() > 0) {
                snapshot.merge(item.getVariantId(), item.getQuantity(), Integer::sum);
            }
        }
        if (snapshot.isEmpty()) {
            standaloneSessionCarts.remove(sessionId);
        } else {
            standaloneSessionCarts.put(sessionId, Collections.unmodifiableMap(snapshot));
        }
    }

    // Xóa sạch dữ liệu session
    public void clearSession(HttpSession session) {
        if (session == null) return;
        Map<Integer, Integer> removed = standaloneSessionCarts.remove(session.getId());
        if (removed != null && !removed.isEmpty()) {
            notifyVariantsChanged(removed.keySet());
        }
    }

    // Xử lý chức năng destroyed
    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        if (se == null || se.getSession() == null) return;
        Map<Integer, Integer> removed = standaloneSessionCarts.remove(se.getSession().getId());
        if (removed != null && !removed.isEmpty()) {
            notifyVariantsChanged(removed.keySet());
        }
    }

    // Xử lý chức năng map
    public Map<Integer, Integer> reservedMap() {
        Map<Integer, Integer> map = new HashMap<>();
        for (Map<String, Object> row : heldItems.sumActiveReservedByVariant(now())) {
            Number vId = (Number) row.get("variantId");
            Number qty = (Number) row.get("quantity");
            if (vId != null && qty != null && qty.intValue() > 0) {
                map.merge(vId.intValue(), qty.intValue(), Integer::sum);
            }
        }
        for (Map<Integer, Integer> sessionMap : standaloneSessionCarts.values()) {
            for (Map.Entry<Integer, Integer> e : sessionMap.entrySet()) {
                if (e.getValue() != null && e.getValue() > 0) {
                    map.merge(e.getKey(), e.getValue(), Integer::sum);
                }
            }
        }
        return map;
    }

    // Xử lý chức năng for variant
    public int reservedForVariant(Integer variantId) {
        if (variantId == null) return 0;
        int dbReserved = heldItems.sumActiveReservedForVariant(variantId, now());
        int memReserved = 0;
        for (Map<Integer, Integer> sessionMap : standaloneSessionCarts.values()) {
            memReserved += sessionMap.getOrDefault(variantId, 0);
        }
        return dbReserved + memReserved;
    }

    // Xử lý chức năng by others in pos
    public int reservedByOthersInPos(Integer variantId, HttpSession currentPosSession) {
        if (variantId == null) return 0;
        Long currentHoldId = currentPosSession != null ? (Long) currentPosSession.getAttribute("posLoadedHold") : null;
        String currentSessionId = currentPosSession != null ? currentPosSession.getId() : null;

        int dbOther = heldItems.sumActiveReservedForVariantExcludingHold(variantId, now(), currentHoldId);
        int memOther = 0;
        for (Map.Entry<String, Map<Integer, Integer>> entry : standaloneSessionCarts.entrySet()) {
            if (currentHoldId == null && currentSessionId != null && currentSessionId.equals(entry.getKey())) {
                continue;
            }
            memOther += entry.getValue().getOrDefault(variantId, 0);
        }
        return dbOther + memOther;
    }

    // Xử lý chức năng quantity for pos session
    public int maxQuantityForPosSession(ProductVariant variant, HttpSession currentPosSession) {
        if (variant == null || variant.getId() == null) return 0;
        int physical = variant.getQuantity() != null ? variant.getQuantity() : 0;
        return Math.max(0, physical - reservedByOthersInPos(variant.getId(), currentPosSession));
    }

    // Xử lý chức năng online
    public int availableOnline(ProductVariant variant) {
        if (variant == null || variant.getId() == null) return 0;
        int physical = variant.getQuantity() != null ? variant.getQuantity() : 0;
        return Math.max(0, physical - reservedForVariant(variant.getId()));
    }

    // Xử lý chức năng map for variants
    public Map<Integer, Integer> availableMapForVariants(Collection<ProductVariant> variantList) {
        if (variantList == null || variantList.isEmpty()) return Map.of();
        Map<Integer, Integer> reserved = reservedMap();
        Map<Integer, Integer> result = new HashMap<>();
        for (ProductVariant v : variantList) {
            if (v == null || v.getId() == null) continue;
            int physical = v.getQuantity() != null ? v.getQuantity() : 0;
            result.put(v.getId(), Math.max(0, physical - reserved.getOrDefault(v.getId(), 0)));
        }
        return result;
    }

    // Xử lý chức năng stock snapshot
    public Map<String, Object> productStockSnapshot(Integer productId) {
        if (productId == null) return Map.of();
        List<ProductVariant> active = variants.findByProduct_IdAndStatusTrue(productId);
        Map<Integer, Integer> reserved = reservedMap();
        Map<String, Integer> variantMap = new LinkedHashMap<>();
        int totalStock = 0;
        for (ProductVariant v : active) {
            int physical = v.getQuantity() != null ? v.getQuantity() : 0;
            int avail = Math.max(0, physical - reserved.getOrDefault(v.getId(), 0));
            variantMap.put(String.valueOf(v.getId()), avail);
            totalStock += avail;
        }
        return Map.of(
                "productId", productId,
                "totalStock", totalStock,
                "variants", variantMap
        );
    }

    private static final int MAX_SSE_EMITTERS = 60;
    private static final long SSE_TIMEOUT_MS = 300_000L;

    // Xử lý chức năng subscribe
    public SseEmitter subscribe() {
        while (emitters.size() >= MAX_SSE_EMITTERS) {
            SseEmitter oldest = emitters.remove(0);
            try {
                oldest.complete();
            } catch (Exception ignored) {
            }
        }
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(e -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("ok", MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    // Xử lý chức năng heartbeat
    @Scheduled(fixedDelay = 25_000L)
    public void heartbeat() {
        if (emitters.isEmpty()) return;
        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception ex) {
                dead.add(emitter);
            }
        }
        if (!dead.isEmpty()) {
            emitters.removeAll(dead);
        }
    }

    // Gửi thông báo variants changed after commit
    public void notifyVariantsChangedAfterCommit(Collection<Integer> variantIds) {
        if (variantIds == null || variantIds.isEmpty()) return;
        Set<Integer> idsCopy = new LinkedHashSet<>(variantIds);
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                // Xử lý chức năng commit
                @Override
                public void afterCommit() {
                    notifyVariantsChanged(idsCopy);
                }
            });
        } else {
            notifyVariantsChanged(idsCopy);
        }
    }

    // Gửi thông báo variants changed
    public void notifyVariantsChanged(Collection<Integer> variantIds) {
        if (variantIds == null || variantIds.isEmpty() || emitters.isEmpty()) return;
        try {
            List<ProductVariant> affected = variants.findAllById(variantIds);
            if (affected.isEmpty()) return;
            Map<Integer, Integer> reserved = reservedMap();

            Map<String, Integer> variantQuantities = new LinkedHashMap<>();
            Map<String, Integer> physicalQuantities = new LinkedHashMap<>();
            Map<String, Map<String, Object>> variantPrices = new LinkedHashMap<>();
            Set<Integer> productIds = new LinkedHashSet<>();

            var affectedPriceMap = pricingService != null
                    ? pricingService.calculatePrices(affected)
                    : Map.<Integer, com.example.demodatn.dto.donhang.PriceInfo>of();

            for (ProductVariant v : affected) {
                int physical = v.getQuantity() != null ? v.getQuantity() : 0;
                int avail = Math.max(0, physical - reserved.getOrDefault(v.getId(), 0));
                String vidKey = String.valueOf(v.getId());
                variantQuantities.put(vidKey, avail);
                physicalQuantities.put(vidKey, physical);

                var pInfo = affectedPriceMap.get(v.getId());
                java.math.BigDecimal origPrice = pInfo != null && pInfo.getOriginalPrice() != null ? pInfo.getOriginalPrice() : (v.getPrice() != null ? v.getPrice() : java.math.BigDecimal.ZERO);
                java.math.BigDecimal finalPrice = pInfo != null && pInfo.getFinalPrice() != null ? pInfo.getFinalPrice() : origPrice;
                boolean hasPromo = pInfo != null && pInfo.isHasPromotion();
                int discountPct = pInfo != null ? pInfo.getDiscountPercentage() : 0;
                String promoName = pInfo != null && pInfo.getPromotionName() != null ? pInfo.getPromotionName() : "";
                String discountLabel = pInfo != null && pInfo.getDiscountLabel() != null ? pInfo.getDiscountLabel() : "";

                Map<String, Object> vp = new LinkedHashMap<>();
                vp.put("originalPrice", origPrice);
                vp.put("finalPrice", finalPrice);
                vp.put("hasPromotion", hasPromo);
                vp.put("discountPercentage", discountPct);
                vp.put("promotionName", promoName);
                vp.put("discountLabel", discountLabel);
                variantPrices.put(vidKey, vp);

                if (v.getProduct() != null && v.getProduct().getId() != null) {
                    productIds.add(v.getProduct().getId());
                }
            }

            Map<String, Integer> productTotals = new LinkedHashMap<>();
            Map<String, Map<String, Object>> productPrices = new LinkedHashMap<>();
            for (Integer pid : productIds) {
                List<ProductVariant> prodVariants = variants.findByProduct_IdAndStatusTrue(pid);
                var prodPriceMap = pricingService != null
                        ? pricingService.calculatePrices(prodVariants)
                        : Map.<Integer, com.example.demodatn.dto.donhang.PriceInfo>of();
                int sum = 0;
                java.math.BigDecimal minFinal = null;
                java.math.BigDecimal minOrigForFinal = null;
                boolean prodHasPromo = false;
                int maxDiscountPct = 0;

                for (ProductVariant pv : prodVariants) {
                    int phys = pv.getQuantity() != null ? pv.getQuantity() : 0;
                    sum += Math.max(0, phys - reserved.getOrDefault(pv.getId(), 0));
                    var pInfo = prodPriceMap.get(pv.getId());
                    java.math.BigDecimal orig = pInfo != null && pInfo.getOriginalPrice() != null ? pInfo.getOriginalPrice() : (pv.getPrice() != null ? pv.getPrice() : java.math.BigDecimal.ZERO);
                    java.math.BigDecimal fin = pInfo != null && pInfo.getFinalPrice() != null ? pInfo.getFinalPrice() : orig;
                    if (minFinal == null || fin.compareTo(minFinal) < 0) {
                        minFinal = fin;
                        minOrigForFinal = orig;
                    }
                    if (pInfo != null && pInfo.isHasPromotion()) {
                        prodHasPromo = true;
                        maxDiscountPct = Math.max(maxDiscountPct, pInfo.getDiscountPercentage());
                    }
                }
                String pidKey = String.valueOf(pid);
                productTotals.put(pidKey, sum);
                if (minFinal != null) {
                    Map<String, Object> pp = new LinkedHashMap<>();
                    pp.put("minFinalPrice", minFinal);
                    pp.put("minOriginalPrice", minOrigForFinal != null ? minOrigForFinal : minFinal);
                    pp.put("hasPromotion", prodHasPromo);
                    pp.put("discountPercentage", maxDiscountPct);
                    productPrices.put(pidKey, pp);
                }
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("variants", variantQuantities);
            payload.put("physicalVariants", physicalQuantities);
            payload.put("variantPrices", variantPrices);
            payload.put("products", productTotals);
            payload.put("productPrices", productPrices);
            payload.put("timestamp", System.currentTimeMillis());

            List<SseEmitter> dead = new ArrayList<>();
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().name("stock-update").data(payload, MediaType.APPLICATION_JSON));
                } catch (Exception ex) {
                    dead.add(emitter);
                }
            }
            if (!dead.isEmpty()) {
                emitters.removeAll(dead);
            }
        } catch (Exception ex) {
            log.debug("Không thể gửi sự kiện đồng bộ tồn kho SSE: {}", ex.getMessage());
        }
    }
}
