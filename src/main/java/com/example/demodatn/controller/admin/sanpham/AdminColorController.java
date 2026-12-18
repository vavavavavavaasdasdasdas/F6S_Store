package com.example.demodatn.controller.admin.sanpham;

import com.example.demodatn.dto.sanpham.LookupForm;
import com.example.demodatn.entity.sanpham.Product;
import com.example.demodatn.entity.sanpham.Color;
import com.example.demodatn.repository.sanpham.*;
import com.example.demodatn.service.sanpham.ColorService;
import com.example.demodatn.exception.CatalogValidationException;
import com.example.demodatn.util.Pagination;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.ArrayList;
import java.util.List;

// Controller xử lý yêu cầu web cho AdminColorController
@Controller @RequestMapping("/admin/colors") @RequiredArgsConstructor
public class AdminColorController {
    private final ColorRepository colors;
    private final ProductVariantRepository products;
    private final ColorService service;
    private final Pagination pagination;

    @ModelAttribute public void common(Model model) {
        model.addAttribute("kind","colors");model.addAttribute("lookupTitle","Màu sắc");
    }
    @GetMapping public String list(@RequestParam(defaultValue="") String keyword,
                                   @RequestParam(required=false) Boolean status,
                                   @RequestParam(required=false) Boolean inUse,
                                   @RequestParam(defaultValue="0") String page,
                                   Model model) {
        String kw = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Specification<Color> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (kw != null) {
                predicates.add(cb.or(cb.like(cb.lower(root.get("name")), "%" + kw.toLowerCase() + "%"),cb.like(cb.lower(root.get("code")),"%"+kw.toLowerCase()+"%")));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (inUse != null) {
                var sq = query.subquery(Integer.class);
                var p = sq.from(com.example.demodatn.entity.sanpham.ProductVariant.class);
                sq.select(cb.literal(1)).where(cb.equal(p.get("color").get("id"), root.get("id")));
                predicates.add(inUse ? cb.exists(sq) : cb.not(cb.exists(sq)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        var items=pagination.load(page,Sort.by("id"),p->colors.findAll(spec, p));
        var usage=new java.util.HashMap<Integer,Long>();
        products.colorUsage().forEach(r->usage.put(((Number)r.get("colorId")).intValue(),((Number)r.get("usageCount")).longValue()));
        model.addAttribute("items",items);
        model.addAttribute("keyword",kw);
        model.addAttribute("status",status);
        model.addAttribute("inUse",inUse);
        int activeFilterCount = 0;
        if (kw != null) activeFilterCount++;
        if (status != null) activeFilterCount++;
        if (inUse != null) activeFilterCount++;
        model.addAttribute("activeFilterCount", activeFilterCount);
        model.addAttribute("colorUsage",usage);
        return "admin/mau-sac/danh-sach";
    }
    @GetMapping("/create") public String create(Model model) {
        model.addAttribute("lookup",new LookupForm());return "admin/mau-sac/bieu-mau";
    }
    @GetMapping("/edit/{id}") public String edit(@PathVariable Integer id,Model model) {
        var sole=service.get(id);var form=new LookupForm();form.setId(id);form.setCode(sole.getCode());form.setValue(sole.getName());form.setStatus(sole.getStatus());form.setHexCode(sole.getHexCode());
        model.addAttribute("lookup",form);return "admin/mau-sac/bieu-mau";
    }
    @PostMapping("/save") public String save(@Valid @ModelAttribute("lookup") LookupForm form,BindingResult errors,RedirectAttributes flash) {
        if(!errors.hasErrors())try {
            service.save(form);flash.addFlashAttribute("message","Đã lưu màu sắc.");return "redirect:/admin/colors";
        } catch(CatalogValidationException ex){errors.rejectValue(ex.getField(),"invalid",ex.getMessage());}
          catch(DataIntegrityViolationException ex){errors.rejectValue("value","duplicate","Tên màu sắc đã tồn tại hoặc dữ liệu vừa thay đổi.");}
        return "admin/mau-sac/bieu-mau";
    }
    @PostMapping("/toggle-status/{id}") public Object toggle(@PathVariable Integer id,
            jakarta.servlet.http.HttpServletRequest request,RedirectAttributes flash) {
        service.toggle(id);
        var color = service.get(id);
        boolean nextStatus = Boolean.TRUE.equals(color.getStatus());
        String msg = "Đã chuyển màu sắc '" + color.getName() + "' sang trạng thái: " + (nextStatus ? "Hiển thị" : "Ẩn") + ".";
        String xhr = request.getHeader("X-Requested-With");
        String accept = request.getHeader("Accept");
        if ("XMLHttpRequest".equalsIgnoreCase(xhr) || (accept != null && accept.contains("application/json"))) {
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of(
                    "id", id,
                    "active", nextStatus,
                    "stateLabel", nextStatus ? "Đang hiển thị" : "Đang ẩn",
                    "message", msg
            ));
        }
        flash.addFlashAttribute("message", msg);
        return "redirect:/admin/colors";
    }
    @PostMapping("/delete/{id}") public void delete(@PathVariable Integer id) {
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED,
                "Chức năng xóa đã chuyển thành tắt hoạt động.");
    }
}
