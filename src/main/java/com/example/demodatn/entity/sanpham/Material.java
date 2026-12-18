package com.example.demodatn.entity.sanpham;

import jakarta.persistence.*;
import lombok.*;

// Entity ánh xạ bảng dữ liệu Material (bảng: materials)
@Entity
@Table(name = "materials")
@Getter @Setter @NoArgsConstructor
public class Material {
    @Column(name="code",length=20,nullable=false,insertable=false,updatable=false)
    @org.hibernate.annotations.Generated(event=org.hibernate.generator.EventType.INSERT)
    private String code;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "name", nullable = false, unique = true, columnDefinition = "nvarchar(100)")
    @org.hibernate.annotations.Nationalized private String name;
    @Column(name = "status", nullable = false)
    private Boolean status = true;
}
