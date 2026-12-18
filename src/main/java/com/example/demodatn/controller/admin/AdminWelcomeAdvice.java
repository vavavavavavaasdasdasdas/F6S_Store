package com.example.demodatn.controller.admin;

import com.example.demodatn.entity.nhanvien.Employee;
import com.example.demodatn.repository.nhanvien.EmployeeRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

// Controller xử lý yêu cầu web cho AdminWelcomeAdvice
@ControllerAdvice(basePackages = "com.example.demodatn.controller.admin")
@RequiredArgsConstructor
public class AdminWelcomeAdvice {

    private final EmployeeRepository employeeRepository;

    // Xử lý chức năng admin name
    @ModelAttribute("welcomeAdminName")
    public String welcomeAdminName(HttpServletRequest request, Principal principal) {
        if (principal == null || !"GET".equalsIgnoreCase(request.getMethod())) {
            return null;
        }
        String accept = request.getHeader("Accept");
        if (accept != null && !accept.contains("text/html")) {
            return null;
        }
        HttpSession session = request.getSession(false);
        if (session == null || !Boolean.TRUE.equals(session.getAttribute("customerLoginWelcome"))) {
            return null;
        }
        session.removeAttribute("customerLoginWelcome");
        return employeeRepository.findByUser_Username(principal.getName())
                .map(Employee::getFullName)
                .filter(name -> name != null && !name.isBlank())
                .orElse(principal.getName());
    }
}
