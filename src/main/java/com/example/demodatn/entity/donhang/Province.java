package com.example.demodatn.entity.donhang;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
// Entity ánh xạ bảng dữ liệu Province (bảng: provinces)
@Entity @Table(name="provinces") @Getter @Setter
public class Province {
 @org.hibernate.annotations.Nationalized @Column(name="admin_code",length=2) private String administrativeCode;
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @org.hibernate.annotations.Nationalized @Column(name="name",nullable=false,length=100) private String name;
 @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="zone_code",nullable=false) private ShippingRegion region;
}
