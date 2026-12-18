package com.example.demodatn.entity.sanpham;

import jakarta.persistence.*;
import lombok.*;

// Entity ánh xạ bảng dữ liệu Color (bảng: colors)
@Entity @Table(name="colors")
@Getter @Setter @NoArgsConstructor
public class Color {
    @Column(name="code",length=20,nullable=false,insertable=false,updatable=false)
    @org.hibernate.annotations.Generated(event=org.hibernate.generator.EventType.INSERT)
    private String code;

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @org.hibernate.annotations.Nationalized
    @Column(name="name",nullable=false,unique=true,length=100)
    private String name;
    @Column(name="hex_code",length=7) private String hexCode;
    @Column(name="status",nullable=false)
    private Boolean status=true;
}
