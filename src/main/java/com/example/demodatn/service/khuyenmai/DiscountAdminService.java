package com.example.demodatn.service.khuyenmai;
import com.example.demodatn.dto.khuyenmai.PromotionDto;
import com.example.demodatn.dto.khuyenmai.VoucherDto;
import com.example.demodatn.entity.khuyenmai.Promotion;
import com.example.demodatn.entity.khuyenmai.PromotionDetail;
import com.example.demodatn.entity.khuyenmai.Voucher;
import com.example.demodatn.exception.DiscountValidationException;
import com.example.demodatn.repository.donhang.OrderRepository;
import com.example.demodatn.repository.khachhang.CustomerRepository;
import com.example.demodatn.repository.khuyenmai.PromotionDetailRepository;
import com.example.demodatn.repository.khuyenmai.PromotionRepository;
import com.example.demodatn.repository.khuyenmai.VoucherRepository;
import com.example.demodatn.repository.sanpham.ProductRepository;
import com.example.demodatn.repository.sanpham.ProductVariantRepository;
import com.example.demodatn.entity.sanpham.ProductVariant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.HashSet;
import java.util.Locale;

// Service xử lý logic nghiệp vụ cho DiscountAdminService
@Service @RequiredArgsConstructor
public class DiscountAdminService {
    private final VoucherRepository vouchers;
    private final PromotionRepository promotions;
    private final PromotionDetailRepository details;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final OrderRepository orders;
    private final DiscountEffectivity effectivity;
    private final JdbcTemplate jdbc;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demodatn.service.donhang.PosStockReservationService stockReservations;

    // Gửi thông báo promotion variants
    private void notifyPromotionVariants(Integer promotionId) {
        if (stockReservations == null || promotionId == null) return;
        var rows = details.findByPromotion_Id(promotionId);
        Set<Integer> variantIds = new HashSet<>();
        for (var row : rows) {
            if (row.getProductVariant() != null && row.getProductVariant().getId() != null) {
                variantIds.add(row.getProductVariant().getId());
            } else if (row.getProduct() != null && row.getProduct().getId() != null) {
                variants.findByProduct_IdAndStatusTrue(row.getProduct().getId())
                        .forEach(v -> variantIds.add(v.getId()));
            }
        }
        if (!variantIds.isEmpty()) {
            stockReservations.notifyVariantsChangedAfterCommit(variantIds);
        }
    }

    // Xử lý chức năng expired
    @Transactional
    public int deactivateExpired() {
        LocalDateTime now = effectivity.now();
        int vCount = vouchers.deactivateExpired(now.toLocalDate().atStartOfDay());
        int pCount = promotions.deactivateExpired(now);
        return vCount + pCount;
    }

    // Xử lý chức năng voucher code
    @Transactional(readOnly = true)
    public synchronized String nextVoucherCode() {
        Integer maxNum = null;
        try {
            maxNum = jdbc.queryForObject(
                "SELECT MAX(TRY_CAST(SUBSTRING(code, 4, 20) AS INT)) FROM vouchers WHERE code LIKE 'PGG[0-9]%'",
                Integer.class
            );
        } catch (Exception ignored) {
        }
        int next = (maxNum != null ? maxNum : 0) + 1;
        String candidate = String.format(Locale.ROOT, "PGG%05d", next);
        while (vouchers.existsByCodeIgnoreCaseAndIdNot(candidate, -1)) {
            next++;
            candidate = String.format(Locale.ROOT, "PGG%05d", next);
        }
        return candidate;
    }

    // Xử lý chức năng promotion code
    @Transactional(readOnly = true)
    public synchronized String nextPromotionCode() {
        Integer maxNum = null;
        try {
            maxNum = jdbc.queryForObject(
                "SELECT MAX(TRY_CAST(SUBSTRING(code, 3, 20) AS INT)) FROM promotions WHERE code LIKE 'KM[0-9]%'",
                Integer.class
            );
        } catch (Exception ignored) {
        }
        int next = (maxNum != null ? maxNum : 0) + 1;
        return String.format(Locale.ROOT, "KM%03d", next);
    }

    // Xử lý chức năng voucher
    public Voucher voucher(Integer id) { return vouchers.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)); }
    // Xử lý chức năng promotion
    public Promotion promotion(Integer id) { return promotions.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)); }
    // Xử lý chức năng dates
    private void dates(LocalDateTime start,LocalDateTime end) {
        if(start==null || end==null || !end.isAfter(start)) throw new DiscountValidationException("endDate","Kết thúc phải sau thời điểm bắt đầu.");
    }
    // Lưu thông tin voucher
    @Transactional
    public Voucher saveVoucher(VoucherDto f) {
        if(f.getStartDate()==null||f.getEndDate()==null||f.getEndDate().toLocalDate().isBefore(f.getStartDate().toLocalDate()))throw new DiscountValidationException("endDate","Ngày kết thúc không được trước ngày bắt đầu.");
        String rawCode = f.getCode();
        String code;
        if (rawCode == null || rawCode.trim().isEmpty()) {
            code = nextVoucherCode();
        } else {
            code = VoucherService.normalize(rawCode);
        }
        if(vouchers.existsByCodeIgnoreCaseAndIdNot(code,f.getId()==null ? -1 : f.getId())) throw new DiscountValidationException("code","Mã phiếu giảm giá đã tồn tại.");
        if(!Set.of("PERCENT","FIXED").contains(f.getDiscountType())) throw new DiscountValidationException("discountType","Loại phiếu giảm giá không hợp lệ.");
        if(f.getDiscountValue()==null || f.getDiscountValue().signum()<=0 || ("PERCENT".equals(f.getDiscountType()) && (f.getDiscountValue().compareTo(BigDecimal.ONE)<0 || f.getDiscountValue().compareTo(BigDecimal.valueOf(100))>0))) throw new DiscountValidationException("discountValue","Phần trăm từ 1–100; số tiền phải lớn hơn 0.");
        if(f.getMaxDiscount()!=null && f.getMaxDiscount().signum()<=0) throw new DiscountValidationException("maxDiscount","Giảm tối đa phải lớn hơn 0.");
        Voucher v=f.getId()==null ? new Voucher() : vouchers.findForUpdate(f.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        v.setCode(code);v.setName(f.getName().trim());v.setDiscountType(f.getDiscountType());v.setDiscountValue(f.getDiscountValue());
        v.setMinOrderValue(f.getMinOrderValue()==null ? BigDecimal.ZERO : f.getMinOrderValue());
        v.setMaxDiscount("PERCENT".equals(f.getDiscountType()) ? f.getMaxDiscount() : null);
        v.setStartDate(f.getStartDate());v.setEndDate(f.getEndDate().toLocalDate().atStartOfDay());v.setIsPublic(true);v.setCustomer(null);v.setStatus(f.getStatus());
        if (effectivity.isVoucherExpired(v)) {
            v.setStatus(false);
        }
        // usedCount is deliberately not bindable from the Admin form.
        return vouchers.saveAndFlush(v);
    }
    // Xóa voucher
    @Transactional
    public String deleteVoucher(Integer id) {
        throw new ResponseStatusException(HttpStatus.METHOD_NOT_ALLOWED,"Không được xóa phiếu giảm giá. Hãy tạm dừng hoạt động.");
    }
    // Lưu thông tin promotion
    @Transactional
    public Promotion savePromotion(PromotionDto f) {
        dates(f.getStartDate(),f.getEndDate());
        if(!Set.of("PERCENT","AMOUNT").contains(f.getDiscountType()))throw new DiscountValidationException("discountType","Chọn loại giảm hợp lệ.");
        if(f.getDiscountValue()==null||f.getDiscountValue().signum()<=0||f.getDiscountValue().stripTrailingZeros().scale()>0||f.getDiscountValue().precision()-f.getDiscountValue().scale()>16||("PERCENT".equals(f.getDiscountType())&&f.getDiscountValue().compareTo(BigDecimal.valueOf(100))>0))throw new DiscountValidationException("discountValue","Giá trị là số nguyên dương; phần trăm từ 1 đến 100.");
        if (f.getId() == null) {
            try {
                Integer maxNum = jdbc.queryForObject(
                    "SELECT MAX(TRY_CAST(SUBSTRING(code, 3, 20) AS INT)) FROM promotions WHERE code LIKE 'KM[0-9]%'",
                    Integer.class
                );
                int nextVal = (maxNum != null ? maxNum : 0) + 1;
                Long currentSeq = jdbc.queryForObject(
                    "SELECT CAST(current_value AS BIGINT) FROM sys.sequences WHERE name = 'promotions_code_seq'",
                    Long.class
                );
                if (currentSeq != null && currentSeq < nextVal) {
                    jdbc.execute("ALTER SEQUENCE dbo.promotions_code_seq RESTART WITH " + nextVal);
                }
            } catch (Exception ignored) {
            }
        }
        Promotion p=f.getId()==null ? new Promotion() : promotions.findForUpdate(f.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        p.setName(f.getName().trim());p.setDiscountType(f.getDiscountType());p.setDiscountValue(f.getDiscountValue());p.setStartDate(f.getStartDate());p.setEndDate(f.getEndDate());p.setStatus(f.getStatus());
        if (effectivity.isPromotionExpired(p)) {
            p.setStatus(false);
        }
        Promotion saved = promotions.saveAndFlush(p);
        notifyPromotionVariants(saved.getId());
        return saved;
    }
    // Xử lý chức năng products
    @Transactional
    public void selectProducts(Integer id,List<Integer> ids) {
        Promotion p=promotions.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        Set<Integer> unique=new HashSet<>(ids);
        var chosen=products.findAllById(unique);
        if(chosen.size()!=unique.size()) throw new IllegalArgumentException("Có sản phẩm không tồn tại; tải lại danh sách.");
        details.deleteByPromotion_Id(id);details.flush();
        for(var product:chosen) { var d=new PromotionDetail();d.setPromotion(p);d.setProduct(product);details.save(d); }
    }
    // Xử lý chức năng variant page
    @Transactional
    public void selectVariantPage(Integer id, List<Integer> visible, List<Integer> chosen) {
        Promotion promotion = promotions.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!visible.containsAll(chosen)) throw new IllegalArgumentException("Danh sách biến thể không hợp lệ.");
        var selected = variants.findAllById(new HashSet<>(chosen));
        if (selected.size() != new HashSet<>(chosen).size()) {
            throw new IllegalArgumentException("Có biến thể không tồn tại. Tải lại danh sách.");
        }
        var visibleVariants = variants.findAllById(visible);
        Set<Integer> visibleProductIds = visibleVariants.stream()
                .filter(v -> v.getProduct() != null)
                .map(v -> v.getProduct().getId())
                .collect(Collectors.toSet());
        if (!visibleProductIds.isEmpty()) {
            details.deleteLegacyProductRows(id, visibleProductIds);
        }
        details.deleteByPromotion_IdAndProductVariant_IdIn(id, visible);
        details.flush();
        for (var variant : selected) {
            var row = new PromotionDetail();
            row.setPromotion(promotion);
            row.setProductVariant(variant);
            row.setProduct(variant.getProduct());
            details.save(row);
        }
        if (stockReservations != null && visible != null && !visible.isEmpty()) {
            stockReservations.notifyVariantsChangedAfterCommit(visible);
        }
    }

    // Xử lý chức năng product page
    @Transactional
    public void selectProductPage(Integer id,List<Integer> visible,List<Integer> chosen) {
        Promotion promotion=promotions.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!visible.containsAll(chosen))throw new IllegalArgumentException("Danh sách sản phẩm không hợp lệ.");
        var selected=products.findAllById(new HashSet<>(chosen));
        if(selected.size()!=new HashSet<>(chosen).size()||selected.stream().anyMatch(p->!Boolean.TRUE.equals(p.getStatus())))throw new IllegalArgumentException("Chỉ chọn sản phẩm đang bán. Tải lại danh sách.");
        details.deleteAll(details.findByPromotion_IdAndProduct_IdIn(id,visible));details.flush();
        for(var product:selected){var row=new PromotionDetail();row.setPromotion(promotion);row.setProduct(product);details.save(row);}
    }
    // Xử lý chức năng status
    @Transactional
    public Voucher voucherStatus(Integer id,boolean active){
        var v=vouchers.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(effectivity.isVoucherExpired(v)){
            v.setStatus(false);
            if(active)throw new IllegalArgumentException("Phiếu giảm giá đã hết hạn. Vui lòng cập nhật ngày kết thúc trước khi kích hoạt.");
            return v;
        }
        v.setStatus(active);
        return v;
    }
    // Xử lý chức năng status
    @Transactional
    public Promotion promotionStatus(Integer id,boolean active){
        var p=promotions.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(effectivity.isPromotionExpired(p)){
            p.setStatus(false);
            if(active)throw new IllegalArgumentException("Đợt giảm giá đã hết hạn. Vui lòng cập nhật thời gian kết thúc trước khi kích hoạt.");
            return p;
        }
        p.setStatus(active);
        notifyPromotionVariants(p.getId());
        return p;
    }
    // Xóa promotion
    @Transactional
    public void deletePromotion(Integer id) {
        Promotion p=promotions.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        details.deleteByPromotion_Id(id);details.flush();promotions.delete(p);
    }
}
