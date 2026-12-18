package com.example.demodatn.controller.auth;

import com.example.demodatn.service.nhanvien.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Controller xử lý yêu cầu web cho PasswordResetController
@Controller
@RequiredArgsConstructor
public class PasswordResetController {

    private final PasswordResetService resetService;

    // Xử lý chức năng form (URL: /forgot-password)
    @GetMapping("/forgot-password")
    public String forgotForm() {
        return "auth/quen-mat-khau";
    }

    // Xử lý chức năng submit (URL: /forgot-password)
    @PostMapping("/forgot-password")
    public String forgotSubmit(@RequestParam(defaultValue = "") String identifier, Model model) {
        String value = identifier.trim();
        model.addAttribute("identifier", value);
        if (value.isEmpty()) {
            model.addAttribute("formError", "Vui lòng nhập email hoặc tên đăng nhập.");
            return "auth/quen-mat-khau";
        }
        if (value.length() > 255) {
            model.addAttribute("formError", "Thông tin nhập vào quá dài.");
            return "auth/quen-mat-khau";
        }
        if (value.contains("@") && !value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            model.addAttribute("formError", "Email không đúng định dạng.");
            return "auth/quen-mat-khau";
        }
        switch (resetService.requestReset(value)) {
            case SENT -> {
                model.addAttribute("sent", true);
                model.addAttribute("formMessage", "Đã gửi email xác nhận. Vui lòng kiểm tra hộp thư (kể cả mục Spam) và bấm vào liên kết trong vòng "
                        + PasswordResetService.TOKEN_TTL_SECONDS / 60 + " phút để đặt lại mật khẩu.");
            }
            case NOT_FOUND -> model.addAttribute("formError", "Không tìm thấy tài khoản đang hoạt động có email/tên đăng nhập này.");
            case COOLDOWN -> model.addAttribute("formError", "Bạn vừa yêu cầu gần đây. Vui lòng đợi 1 phút rồi thử lại.");
            case MAIL_FAILED -> model.addAttribute("formError", "Hệ thống chưa gửi được email. Vui lòng thử lại sau hoặc liên hệ cửa hàng.");
        }
        return "auth/quen-mat-khau";
    }

    // Đặt lại mặc định form (URL: /reset-password)
    @GetMapping("/reset-password")
    public String resetForm(@RequestParam(defaultValue = "") String token, Model model) {
        model.addAttribute("token", token);
        var user = resetService.validateToken(token);
        if (user.isEmpty()) {
            model.addAttribute("invalidToken", true);
        } else {
            model.addAttribute("username", user.get().getUsername());
        }
        return "auth/dat-lai-mat-khau";
    }

    // Đặt lại mặc định submit (URL: /reset-password)
    @PostMapping("/reset-password")
    public String resetSubmit(@RequestParam(defaultValue = "") String token,
                              @RequestParam(defaultValue = "") String newPassword,
                              @RequestParam(defaultValue = "") String confirmPassword,
                              Model model, RedirectAttributes ra) {
        try {
            resetService.resetPassword(token, newPassword, confirmPassword);
            ra.addFlashAttribute("message", "Đổi mật khẩu thành công! Email thông báo đã được gửi tới bạn. Vui lòng đăng nhập bằng mật khẩu mới.");
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("token", token);
            var user = resetService.validateToken(token);
            if (user.isEmpty()) model.addAttribute("invalidToken", true);
            else model.addAttribute("username", user.get().getUsername());
            model.addAttribute("formError", ex.getMessage());
            return "auth/dat-lai-mat-khau";
        }
    }
}
