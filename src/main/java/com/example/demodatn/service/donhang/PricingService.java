package com.example.demodatn.service.donhang;
import com.example.demodatn.service.sanpham.ProductSalePolicy;
import com.example.demodatn.dto.donhang.PriceInfo;
import com.example.demodatn.entity.khuyenmai.Promotion;
import com.example.demodatn.entity.khuyenmai.PromotionDetail;
import com.example.demodatn.entity.sanpham.ProductVariant;
import com.example.demodatn.repository.khuyenmai.PromotionDetailRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

// Service xử lý logic nghiệp vụ cho PricingService
@Service
@RequiredArgsConstructor
public class PricingService {

    private final PromotionDetailRepository promotionDetailRepository;
    private final com.example.demodatn.repository.sanpham.ProductVariantRepository variants;
    private final com.example.demodatn.service.khuyenmai.DiscountEffectivity effectivity;

    // Xử lý chức năng for variant
    public PriceInfo priceForVariant(Integer id) {
        return calculatePrice(variants.findById(id).orElseThrow(()->new IllegalArgumentException("Sản phẩm không tồn tại.")));
    }

    // Làm mới dữ liệu cart
    public BigDecimal refreshCart(List<com.example.demodatn.dto.donhang.CartItemDto> cart) {
        BigDecimal total=BigDecimal.ZERO;
        for(var item:cart) {
            var variant=variants.findById(item.getVariantId()).orElseThrow(()->new IllegalArgumentException("Sản phẩm không tồn tại."));
            if(!ProductSalePolicy.isSelling(variant) || item.getQuantity()==null || item.getQuantity()<=0 || variant.getQuantity()<item.getQuantity()) throw new IllegalArgumentException("Sản phẩm đã ngừng bán hoặc không đủ tồn kho: "+variant.getProduct().getName());
            item.setMaterialName(variant.getMaterial().getName());
            item.setColorName(variant.getColor().getName()); item.setSoleName(variant.getSole().getName());
            item.setProductCode(variant.getProduct().getCode()); item.setVariantCode(variant.getMa());
            var pInfo = calculatePrice(variant);
            item.setPrice(pInfo.getFinalPrice());
            item.setOriginalPrice(pInfo.getOriginalPrice());
            item.setHasPromotion(pInfo.isHasPromotion());
            item.setPromotionName(pInfo.getPromotionName());
            item.setPromotionDiscountLabel(pInfo.getDiscountLabel());
            total=total.add(item.getTotalPrice());
        }
        return total;
    }

    // Tính toán price
    public PriceInfo calculatePrice(ProductVariant variant) {
        if (variant == null) return null;
        var promoDetails = promotionDetailRepository.findByProductVariant_Id(variant.getId());
        if (promoDetails.isEmpty() && variant.getProduct() != null) {
            promoDetails = promotionDetailRepository.findByProductId(variant.getProduct().getId());
        }
        return calculatePrice(variant, promoDetails);
    }

    // Tính toán prices
    public java.util.Map<Integer,PriceInfo> calculatePrices(List<ProductVariant> items) {
        if(items.isEmpty()) return java.util.Map.of();
        var variantIds = items.stream().map(ProductVariant::getId).distinct().toList();
        var productIds = items.stream().map(v->v.getProduct().getId()).distinct().toList();

        var variantDetails = promotionDetailRepository.findByProductVariant_IdIn(variantIds).stream()
                .filter(d -> d.getProductVariant() != null)
                .collect(java.util.stream.Collectors.groupingBy(d -> d.getProductVariant().getId()));
        var productDetails = promotionDetailRepository.findByProduct_IdIn(productIds).stream()
                .filter(d -> d.getProduct() != null)
                .collect(java.util.stream.Collectors.groupingBy(d -> d.getProduct().getId()));

        return items.stream().collect(java.util.stream.Collectors.toMap(ProductVariant::getId, v -> {
            var details = variantDetails.get(v.getId());
            if (details == null || details.isEmpty()) {
                details = productDetails.getOrDefault(v.getProduct().getId(), List.of());
            }
            return calculatePrice(v, details);
        }));
    }

    // Tính toán price
    private PriceInfo calculatePrice(ProductVariant variant,List<PromotionDetail> details) {
        BigDecimal originalPrice = variant.getPrice();
        if (originalPrice == null) originalPrice = BigDecimal.ZERO;
        
        BigDecimal maxDiscountValue = BigDecimal.ZERO;
        int maxDiscountPercent = 0;
        boolean hasActivePromo = false;
        Promotion bestPromo = null;
        
        for (PromotionDetail detail : details) {
            Promotion promo = detail.getPromotion();
            if (effectivity.active(promo) && promo.getDiscountValue()!=null && promo.getDiscountValue().signum()>0) {
                BigDecimal discount = BigDecimal.ZERO;
                int percent = 0;
                
                if ("PERCENT".equalsIgnoreCase(promo.getDiscountType()) && promo.getDiscountValue().compareTo(BigDecimal.ONE)>=0 && promo.getDiscountValue().compareTo(BigDecimal.valueOf(100))<=0) {
                    discount = originalPrice.multiply(promo.getDiscountValue()).divide(new BigDecimal(100), 0, RoundingMode.HALF_UP);
                    percent = promo.getDiscountValue().intValue();
                } else if ("AMOUNT".equalsIgnoreCase(promo.getDiscountType())) {
                    discount = promo.getDiscountValue().min(originalPrice.max(BigDecimal.ZERO));
                    if (originalPrice.compareTo(BigDecimal.ZERO) > 0) {
                        percent = discount.multiply(new BigDecimal(100)).divide(originalPrice, 0, RoundingMode.HALF_UP).intValue();
                    }
                }
                
                if (discount.compareTo(maxDiscountValue) > 0) {
                    maxDiscountValue = discount;
                    maxDiscountPercent = percent;
                    hasActivePromo = true;
                    bestPromo = promo;
                }
            }
        }
        
        BigDecimal finalPrice = originalPrice.subtract(maxDiscountValue);
        if (finalPrice.compareTo(BigDecimal.ZERO) < 0) {
            finalPrice = BigDecimal.ZERO;
        }

        String promoName = (bestPromo != null) ? bestPromo.getName() : null;
        String discountType = (bestPromo != null) ? bestPromo.getDiscountType() : null;
        String discountLabel = null;
        if (hasActivePromo && bestPromo != null) {
            if ("PERCENT".equalsIgnoreCase(bestPromo.getDiscountType())) {
                discountLabel = "-" + maxDiscountPercent + "%";
            } else {
                java.text.NumberFormat nf = java.text.NumberFormat.getInstance(new java.util.Locale("vi", "VN"));
                discountLabel = "-" + nf.format(maxDiscountValue) + " đ";
            }
        }
        
        return new PriceInfo(originalPrice, finalPrice, maxDiscountPercent, hasActivePromo, promoName, discountType, maxDiscountValue, discountLabel);
    }
}
