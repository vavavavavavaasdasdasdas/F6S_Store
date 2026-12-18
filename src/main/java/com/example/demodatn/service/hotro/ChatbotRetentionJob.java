package com.example.demodatn.service.hotro;

import com.example.demodatn.repository.hotro.AdminChatAuditRepository;
import com.example.demodatn.repository.hotro.AdminChatConversationRepository;
import com.example.demodatn.repository.hotro.ChatConversationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// Service xử lý logic nghiệp vụ cho ChatbotRetentionJob
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatbotRetentionJob {

    private final ChatConversationRepository conversationRepository;
    private final AdminChatConversationRepository adminChatConversationRepository;
    private final AdminChatAuditRepository adminChatAuditRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final SupportChatImages images;
    private final java.time.Clock clock;
    @org.springframework.beans.factory.annotation.Value("${shop.chat.retention-human-days:180}") private int humanDays;


    // Chạy định kỳ lúc 3:00 sáng mỗi ngày, xóa các cuộc hội thoại cũ hơn 30 ngày
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupOldChatConversations() {
        LocalDateTime cutoff = LocalDateTime.now(clock.withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))).minusDays(30);
        var humanCutoff=LocalDateTime.now(clock.withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))).minusDays(Math.max(30,humanDays));
        var files=jdbc.queryForList("SELECT m.attachment FROM chat_messages m JOIN chat_conversations c ON c.id=m.conversation_id WHERE m.attachment IS NOT NULL AND ((c.has_staff=1 OR c.employee_id IS NOT NULL OR c.waiting_for_staff=1) AND COALESCE(c.last_message_at,c.updated_at)<? OR c.has_staff=0 AND c.employee_id IS NULL AND c.waiting_for_staff=0 AND COALESCE(c.last_message_at,c.updated_at)<?)",String.class,humanCutoff,cutoff);
        int deletedCustomer=conversationRepository.deleteHumanBefore(humanCutoff)+conversationRepository.deleteAutomaticBefore(cutoff);
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization(){@Override public void afterCommit(){files.forEach(images::remove);}});
        if (deletedCustomer > 0) {
            log.info("ChatbotRetentionJob: Đã xóa {} cuộc hội thoại khách hàng hết thời hạn lưu.", deletedCustomer);
        }

        int deletedAdmin = adminChatConversationRepository.deleteOldConversations(cutoff);
        if (deletedAdmin > 0) {
            log.info("ChatbotRetentionJob: Đã xóa {} cuộc hội thoại nội bộ cũ hơn 30 ngày.", deletedAdmin);
        }

        int deletedAudits = adminChatAuditRepository.deleteOldAudits(cutoff);
        if (deletedAudits > 0) {
            log.info("ChatbotRetentionJob: Đã xóa {} bản ghi audit nội bộ cũ hơn 30 ngày.", deletedAudits);
        }
    }
}
