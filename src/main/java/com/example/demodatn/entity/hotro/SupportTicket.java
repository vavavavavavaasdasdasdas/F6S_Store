package com.example.demodatn.entity.hotro;

import com.example.demodatn.entity.khachhang.Customer;
import com.example.demodatn.entity.nhanvien.Employee;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu SupportTicket (bảng: support_tickets)
@Entity
@Table(name = "support_tickets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String ma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "legacy_customer_id")
    private Customer customer;

    @org.hibernate.annotations.Nationalized
    @Column(name = "full_name", nullable = false, length = 100)
    private String hoTen;

    @org.hibernate.annotations.Nationalized
    @Column(name = "contact", nullable = false, length = 100)
    private String lienHe;

    @org.hibernate.annotations.Nationalized
    @Column(name = "content", nullable = false, length = 1000)
    private String noiDung;

    @org.hibernate.annotations.Nationalized
    @Column(name = "chat_excerpt", columnDefinition = "nvarchar(max)")
    private String trichDoanChat;

    @org.hibernate.annotations.Nationalized
    @Column(name = "status", nullable = false, length = 50)
    private String trangThai = "Mới";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handled_by")
    private Employee employee;

    @org.hibernate.annotations.Nationalized
    @Column(name = "answer", columnDefinition = "nvarchar(max)")
    private String traLoi;

    @Column(name = "replied_at")
    private LocalDateTime traLoiLuc;
}
