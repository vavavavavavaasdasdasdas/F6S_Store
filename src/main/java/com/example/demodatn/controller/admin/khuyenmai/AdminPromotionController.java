package com.example.demodatn.controller.admin.khuyenmai;
import com.example.demodatn.dto.khuyenmai.PromotionDto;
import com.example.demodatn.entity.khuyenmai.Promotion;
import com.example.demodatn.entity.khuyenmai.PromotionDetail;
import com.example.demodatn.entity.sanpham.Product;
import com.example.demodatn.entity.sanpham.ProductVariant;
import com.example.demodatn.exception.DiscountValidationException;
import com.example.demodatn.repository.khuyenmai.PromotionDetailRepository;
import com.example.demodatn.repository.khuyenmai.PromotionRepository;
import com.example.demodatn.repository.sanpham.CategoryRepository;
import com.example.demodatn.repository.sanpham.ProductRepository;
import com.example.demodatn.repository.sanpham.ProductVariantRepository;
import com.example.demodatn.service.khuyenmai.DiscountAdminService;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// Controller xử lý yêu cầu web cho AdminPromotionController
@Controller @RequestMapping("/admin/promotions") @RequiredArgsConstructor
public class AdminPromotionController {
    private final PromotionRepository promotions;
    private final PromotionDetailRepository details;
    private final ProductRepository products;
    private final ProductVariantRepository productVariants;
    private final CategoryRepository categories;
    private final DiscountAdminService discounts;
    private final com.example.demodatn.service.khuyenmai.DiscountEffectivity effectivity;
    private final com.example.demodatn.util.Pagination pagination;

    // Cập nhật trạng thái status (URL: /status/{id})
    @PostMapping("/status/{id}") @ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String,Object>> status(@PathVariable Integer id,@RequestParam boolean active){
        try {
            var value=discounts.promotionStatus(id,active);
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of("active",Boolean.TRUE.equals(value.getStatus()) && !effectivity.isPromotionExpired(value),"stateLabel",effectivity.label(effectivity.promotionState(value)),"message","Đã cập nhật hoạt động."));
        } catch (IllegalArgumentException ex) {
            return org.springframework.http.ResponseEntity.badRequest().body(java.util.Map.of("active",false,"stateLabel","Hết hạn","message",ex.getMessage()));
        }
    }
    // Hiển thị danh sách list
    @GetMapping
    public String list(@RequestParam(defaultValue="") String keyword,
                       @RequestParam(required=false) String state,
                       @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue="0") String page,
                       Model model) {
        discounts.deactivateExpired();
        String kw = keyword == null ? "" : keyword.trim();
        String st = (state != null && !state.isBlank()) ? state.trim() : null;


        Specification<Promotion> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!kw.isEmpty()) {
                predicates.add(cb.or(cb.like(cb.lower(root.get("name")), "%" + kw.toLowerCase(Locale.ROOT) + "%"),cb.like(cb.lower(root.get("code")),"%"+kw.toLowerCase(Locale.ROOT)+"%")));
            }
            predicates.add(effectivity.predicate(root,cb,st,false));
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endDate"), from.atStartOfDay()));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("startDate"), to.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        var result=pagination.load(page,Sort.by("id").descending(),p -> promotions.findAll(spec, p));
        model.addAttribute("promotions",result.getContent());
        model.addAttribute("discountEffectivity",effectivity);
        model.addAttribute("dataPage",result);
        model.addAttribute("keyword",keyword);
        model.addAttribute("state",st);
        model.addAttribute("from",from);
        model.addAttribute("to",to);
        int activeFilterCount = 0;
        if (!kw.isEmpty()) activeFilterCount++;
        if (st != null) activeFilterCount++;
        if (from != null) activeFilterCount++;
        if (to != null) activeFilterCount++;
        model.addAttribute("activeFilterCount", activeFilterCount);
        return "admin/khuyen-mai/danh-sach";
    }
    // Tạo mới create (URL: /create)
    @GetMapping("/create")
    public String create(Model model) {
        PromotionDto f = new PromotionDto();
        f.setCode(discounts.nextPromotionCode());
        model.addAttribute("promotion", f);
        return "admin/khuyen-mai/bieu-mau";
    }
    @GetMapping("/edit/{id}") public String edit(@PathVariable Integer id,Model model) { discounts.deactivateExpired(); PromotionDto f=new PromotionDto();BeanUtils.copyProperties(discounts.promotion(id),f);model.addAttribute("promotion",f);return "admin/khuyen-mai/bieu-mau"; }
    @PostMapping("/save") public String save(@Valid @ModelAttribute("promotion") PromotionDto f,BindingResult errors,RedirectAttributes flash) {
        if(!errors.hasErrors()) try { Promotion p=discounts.savePromotion(f);flash.addFlashAttribute("message","Đã lưu đợt giảm giá. Chọn sản phẩm áp dụng.");return "redirect:/admin/promotions/"+p.getId()+"/products"; }
        catch(DiscountValidationException ex) { errors.rejectValue(ex.getField(),"invalid",ex.getMessage()); }
        return "admin/khuyen-mai/bieu-mau";
    }
    // Xử lý chức năng selection (URL: /{id}/products)
    @GetMapping("/{id}/products")
    public String selection(@PathVariable Integer id,
                            @RequestParam(defaultValue="") String q,
                            @RequestParam(required=false) Integer categoryId,
                            @RequestParam(required=false) Boolean applied,
                            @RequestParam(defaultValue="0") String page,
                            Model model) {
        model.addAttribute("promotion",discounts.promotion(id));
        Specification<ProductVariant> filter=(r,x,c)->{
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(c.isTrue(r.get("status")));
            predicates.add(c.isTrue(r.get("product").get("status")));
            if (!q.trim().isEmpty()) {
                String pat = like(q);
                predicates.add(c.or(
                        c.like(c.lower(r.get("product").get("name")), pat, '!'),
                        c.like(c.lower(r.get("product").get("code")), pat, '!'),
                        c.like(c.lower(r.get("code")), pat, '!'),
                        c.like(c.lower(r.get("color").get("name")), pat, '!'),
                        c.like(c.lower(r.get("size").get("sizeValue")), pat, '!')
                ));
            }
            if (categoryId != null) {
                predicates.add(c.equal(r.get("product").get("category").get("id"), categoryId));
            }
            if (applied != null) {
                var sq = x.subquery(Integer.class);
                var d = sq.from(PromotionDetail.class);
                sq.select(c.literal(1)).where(
                        c.equal(d.get("promotion").get("id"), id),
                        c.equal(d.get("productVariant").get("id"), r.get("id"))
                );
                predicates.add(applied ? c.exists(sq) : c.not(c.exists(sq)));
            }
            return c.and(predicates.toArray(new Predicate[0]));
        };
        var result=pagination.load(page,Sort.by(Sort.Direction.ASC, "id"),request->productVariants.findAll(filter,request));
        model.addAttribute("variants",result.getContent());
        model.addAttribute("variantPage",result);
        model.addAttribute("products",result.getContent());
        model.addAttribute("productPage",result);
        model.addAttribute("q",q);
        model.addAttribute("categories",categories.findAll());
        model.addAttribute("categoryId",categoryId);
        model.addAttribute("applied",applied);
        int activeFilterCount = 0;
        if (!q.trim().isEmpty()) activeFilterCount++;
        if (categoryId != null) activeFilterCount++;
        if (applied != null) activeFilterCount++;
        model.addAttribute("activeFilterCount", activeFilterCount);

        var selectedVariantIds = new java.util.HashSet<Integer>();
        var promoDetails = details.findByPromotion_Id(id);
        for (var d : promoDetails) {
            if (d.getProductVariant() != null) {
                selectedVariantIds.add(d.getProductVariant().getId());
            } else if (d.getProduct() != null) {
                for (var v : result.getContent()) {
                    if (v.getProduct() != null && v.getProduct().getId().equals(d.getProduct().getId())) {
                        selectedVariantIds.add(v.getId());
                    }
                }
            }
        }
        model.addAttribute("selected", selectedVariantIds);
        return "admin/khuyen-mai/san-pham-ap-dung";
    }
    // Xử lý chức năng select (URL: /{id}/products)
    @PostMapping("/{id}/products")
    public String select(@PathVariable Integer id,
                         @RequestParam(required=false) List<Integer> productIds,
                         @RequestParam(required=false) List<Integer> variantIds,
                         @RequestParam(required=false) List<Integer> visibleIds,
                         @RequestParam(defaultValue="0") String page,
                         @RequestParam(defaultValue="") String q,
                         @RequestParam(required=false) Integer categoryId,
                         @RequestParam(required=false) Boolean applied,
                         RedirectAttributes flash) {
        List<Integer> chosen = productIds != null ? productIds : (variantIds != null ? variantIds : List.of());
        try { 
            discounts.selectVariantPage(id, visibleIds == null ? List.of() : visibleIds, chosen);
            flash.addFlashAttribute("message", "Đã lưu biến thể áp dụng.");
            flash.addFlashAttribute("selectionSaved", true);
            return "redirect:/admin/promotions";
        }
        catch(IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        String redirect = "redirect:/admin/promotions/"+id+"/products?page="+java.net.URLEncoder.encode(page,java.nio.charset.StandardCharsets.UTF_8)+"&q="+java.net.URLEncoder.encode(q,java.nio.charset.StandardCharsets.UTF_8);
        if (categoryId != null) redirect += "&categoryId=" + categoryId;
        if (applied != null) redirect += "&applied=" + applied;
        return redirect;
    }
    // Xử lý chức năng like
    private String like(String q){return "%"+q.trim().toLowerCase(java.util.Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_").replace("[","![")+"%";}
    @PostMapping("/delete/{id}") public void delete(@PathVariable Integer id) { throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED,"Chức năng xóa đã chuyển thành tắt hoạt động."); }
}
