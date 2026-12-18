package com.example.demodatn.controller.user;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// Controller xử lý yêu cầu web cho PolicyController
@Controller
public class PolicyController {
    // Xử lý chức năng policy (URL: /policy)
    @GetMapping("/policy")
    public String policy() {
        return "user/chinh-sach";
    }
}
