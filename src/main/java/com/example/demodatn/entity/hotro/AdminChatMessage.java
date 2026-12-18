package com.example.demodatn.entity.hotro;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu AdminChatMessage (bảng: admin_chat_messages)
@Entity
@Table(name = "admin_chat_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AdminChatConversation conversation;

    @Column(name = "sender", nullable = false, length = 20)
    private String sender;

    @org.hibernate.annotations.Nationalized
    @Column(name = "content", nullable = false, columnDefinition = "NVARCHAR(MAX)")
    private String noiDung;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "faq_id")
    private ChatbotFaq faq;
}
