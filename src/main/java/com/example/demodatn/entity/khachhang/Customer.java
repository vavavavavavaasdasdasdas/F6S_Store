package com.example.demodatn.entity.khachhang;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu Customer (bảng: customers)
@Entity
@Table(name = "customers")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "customer_code", unique = true)
    private String customerCode;

    @Column(name = "full_name", nullable = false)
    @org.hibernate.annotations.Nationalized private String fullName;

    @Column(unique = true)
    @org.hibernate.annotations.Nationalized private String phone;

    @org.hibernate.annotations.Nationalized private String email;

    @org.hibernate.annotations.Nationalized private String address;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    private Boolean status = true;
    @Column(name="review_window_at",insertable=false,updatable=false) private LocalDateTime reviewWindow;
    @Column(name="review_count",nullable=false,insertable=false,updatable=false) private Integer reviewCount=0;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private com.example.demodatn.entity.nhanvien.User user;
    // Lấy dữ liệu masked so cccd
    @Column(name="citizen_id",length=12) @ToString.Exclude private String soCccd;
    @Column(name="date_of_birth") private java.time.LocalDate ngaySinh;
    @org.hibernate.annotations.Nationalized @Column(name="gender",length=10) private String gioiTinh;
    public String getMaskedSoCccd(){return soCccd==null || soCccd.isBlank()?"Chưa có":"***"+soCccd.substring(Math.max(0,soCccd.length()-4));}
}

