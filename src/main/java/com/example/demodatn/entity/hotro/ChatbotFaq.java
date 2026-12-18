package com.example.demodatn.entity.hotro;

import com.example.demodatn.entity.nhanvien.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Entity ánh xạ bảng dữ liệu ChatbotFaq (bảng: chatbot_faq)
@Entity
@Table(name = "chatbot_faq")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotFaq {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String ma;

    @org.hibernate.annotations.Nationalized
    @Column(name = "question", nullable = false, length = 300)
    private String cauHoi;

    @org.hibernate.annotations.Nationalized
    @Column(name = "keywords", length = 300)
    private String tuKhoa;

    @org.hibernate.annotations.Nationalized
    @Column(name = "answer", nullable = false, length = 1500)
    private String traLoi;

    @Column(name = "visible", nullable = false)
    private Boolean hienThi = true;

    @Column(name = "audience", nullable = false, length = 20)
    private String doiTuong = "KHACH";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;
}
