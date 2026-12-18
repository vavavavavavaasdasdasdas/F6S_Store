package com.example.demodatn.entity.khachhang;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

// Entity ánh xạ bảng dữ liệu ShippingAddress (bảng: shipping_addresses)
@Entity @Table(name="shipping_addresses") @Getter @Setter
public class ShippingAddress {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="customer_id",nullable=false) private Customer customer;
    @org.hibernate.annotations.Nationalized @Column(name="receiver_name",nullable=false,length=100) private String receiverName;
    @Column(name="phone",nullable=false,length=20) private String phone;
    @org.hibernate.annotations.Nationalized @Column(name="address",nullable=false,length=255) private String address;
    @Column(name="is_default",nullable=false) private boolean defaultAddress;
    @Column(name="sort_order",nullable=false,columnDefinition="tinyint") private Integer slot;
    @ManyToOne @JoinColumn(name="province_id") private com.example.demodatn.entity.donhang.Province province;

    // Lấy dữ liệu display street address
    @Column(precision=10,scale=7) private java.math.BigDecimal latitude;
    @Column(precision=10,scale=7) private java.math.BigDecimal longitude;
    @org.hibernate.annotations.Nationalized @Column(name="coordinate_source",length=20) private String coordinateSource;
    @org.hibernate.annotations.Nationalized @Column(name="street_address",length=255) private String streetAddress;
    @ManyToOne @JoinColumn(name="ward_id") private com.example.demodatn.entity.donhang.Ward ward;
    public String getDisplayStreetAddress(){return streetAddress==null?address:streetAddress;}
    // Lấy dữ liệu full address
    public String getFullAddress(){return ward==null?address:getDisplayStreetAddress()+", "+ward.getName()+", "+ward.getProvince().getName();}
    @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
}
