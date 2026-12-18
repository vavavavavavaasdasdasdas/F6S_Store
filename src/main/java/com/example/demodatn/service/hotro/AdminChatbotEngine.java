package com.example.demodatn.service.hotro;

import com.example.demodatn.dto.hotro.AdminChatbotResult;
import org.springframework.security.core.Authentication;

// Service xử lý logic nghiệp vụ cho AdminChatbotEngine
public interface AdminChatbotEngine {
    AdminChatbotResult process(String message, String sessionId, Authentication authentication);
}
