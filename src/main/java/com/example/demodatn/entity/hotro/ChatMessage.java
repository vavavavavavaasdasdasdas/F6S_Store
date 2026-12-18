package com.example.demodatn.entity.hotro;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu ChatMessage (bảng: chat_messages)
@Entity
@Table(name = "chat_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ChatConversation conversation;

    @Column(nullable = false, length = 20)
    private String sender; // USER or BOT

    @org.hibernate.annotations.Nationalized
    @Column(name = "content", nullable = false, length = 2000)
    private String noiDung;

    @org.hibernate.annotations.Nationalized
    @Column(name = "payload_json", columnDefinition = "nvarchar(max)")
    private String payloadJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    @org.hibernate.annotations.Nationalized @Column(name="sender_type",length=20,nullable=false) private String senderType="HE_THONG";
    @Column(name="sender_id") private Integer senderId;
    @org.hibernate.annotations.Nationalized @Column(name="message_type",length=20,nullable=false) private String type="VAN_BAN";
    @org.hibernate.annotations.Nationalized @Column(name="attachment",length=255) private String attachment;
    @Column(name="seen_at") private LocalDateTime seenAt;
    @Column(name="client_id",length=64) private String clientId;
    @Column(name="ip_address",length=45) private String ipAddress;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "faq_id") private ChatbotFaq faq;
}
