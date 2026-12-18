package com.example.demodatn.entity.nhanvien;
import jakarta.persistence.*;
import lombok.*;

// Entity ánh xạ bảng dữ liệu Role (bảng: roles)
@Entity
@Table(name = "roles")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Role {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(unique = true, nullable = false)
    private String name;
}
