package com.example.demodatn.controller.user;
import com.example.demodatn.service.sanpham.ProductFeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import java.security.Principal;
// Controller xử lý yêu cầu web cho ProductFeedbackAdvice
@ControllerAdvice(basePackages="com.example.demodatn.controller.user") @RequiredArgsConstructor
public class ProductFeedbackAdvice {
 private final ProductFeedbackService feedback;
 @ModelAttribute public void feedback(HttpServletRequest request,Model model,Principal principal){
  if(request!=null){
   String path=request.getRequestURI().substring(request.getContextPath().length());
   if(path.startsWith("/api/")||path.startsWith("/admin/support-chat"))return;
  }
  model.addAttribute("feedbackSignedIn",principal!=null);model.addAttribute("reviewSummaries",feedback.summaries());model.addAttribute("favoriteIds",principal==null?java.util.Set.of():feedback.favoriteIds(principal.getName()));
 }
}
