package com.example.demodatn.controller;
import com.example.demodatn.dto.donhang.CartItemDto;
import com.example.demodatn.repository.sanpham.CategoryRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

// Controller xử lý yêu cầu web cho GlobalControllerAdvice
@ControllerAdvice(basePackages = "com.example.demodatn")
@RequiredArgsConstructor
public class GlobalControllerAdvice {

    private final CategoryRepository categoryRepository;

    // Kiểm tra trạng thái api request
    private static boolean isApiRequest(HttpServletRequest request) {
        if (request == null) return false;
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/api/") || path.startsWith("/admin/support-chat");
    }

    // Lấy dữ liệu global categories
    @ModelAttribute("globalCategories")
    public Object getGlobalCategories(HttpServletRequest request) {
        if (isApiRequest(request)) return List.of();
        return categoryRepository.findAll();
    }

    /** Tong so luong san pham trong gio (cung cong thuc voi JSON totalQuantity cua /cart/add-ajax). */
    @ModelAttribute("cartCount")
    public int getCartCount(HttpServletRequest request) {
        if (isApiRequest(request)) return 0;
        HttpSession session = request != null ? request.getSession(false) : null;
        if (session == null) return 0;
        Object cart = session.getAttribute("cart");
        if (!(cart instanceof List<?> items)) return 0;
        int total = 0;
        for (Object o : items) {
            if (o instanceof CartItemDto item && item.getQuantity() != null) total += item.getQuantity();
        }
        return total;
    }
}
