package com.example.demodatn.entity.sanpham;

import jakarta.persistence.*;
import lombok.*;

// Entity ánh xạ bảng dữ liệu Sole (bảng: soles)
@Entity @Table(name="soles")
@Getter @Setter @NoArgsConstructor
public class Sole {
    @Column(name="code",length=20,nullable=false,insertable=false,updatable=false)
    @org.hibernate.annotations.Generated(event=org.hibernate.generator.EventType.INSERT)
    private String code;

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @org.hibernate.annotations.Nationalized
    @Column(name="name",nullable=false,unique=true,length=100)
    private String name;
    @Column(name="status",nullable=false)
    private Boolean status=true;
}
