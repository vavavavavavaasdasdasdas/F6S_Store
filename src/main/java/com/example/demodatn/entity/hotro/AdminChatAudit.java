package com.example.demodatn.entity.hotro;

import com.example.demodatn.entity.nhanvien.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu AdminChatAudit (bảng: admin_chat_audit)
@Entity
@Table(name = "admin_chat_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminChatAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id")
    private AdminChatConversation conversation;

    @Column(name = "role", nullable = false, length = 50)
    private String role;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime thoiGian = LocalDateTime.now();

    @org.hibernate.annotations.Nationalized
    @Column(name = "question_summary", nullable = false, length = 500)
    private String cauHoiTomTat;

    @Column(name = "tools_called", nullable = false, length = 100)
    private String congCuDaGoi;

    @Column(name = "session_id", length = 100)
    private String sessionId;
}
