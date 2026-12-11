package com.example.demodatn.entity.donhang;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
@Entity @Table(name="shipping_zones") @Getter @Setter
public class ShippingRegion {
 @Id @org.hibernate.annotations.Nationalized @Column(name="code",length=10) private String code;
 @org.hibernate.annotations.Nationalized @Column(name="name",nullable=false,length=100) private String name;
 @Column(name="min_days",nullable=false) private int minDays;
 @Column(name="max_days",nullable=false) private int maxDays;
}
