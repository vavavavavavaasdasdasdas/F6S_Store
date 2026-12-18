package com.example.demodatn.entity.donhang;
import com.example.demodatn.entity.nhanvien.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
// Entity ánh xạ bảng dữ liệu ShippingSettings (bảng: shipping_settings)
@Entity @Table(name="shipping_settings") @Getter @Setter
public class ShippingSettings {
    @Id private Integer id;
    @org.hibernate.annotations.Nationalized @Column(name="origin_address",nullable=false,length=255) private String originAddress;
    @Column(name="origin_latitude",nullable=false,precision=10,scale=7) private BigDecimal originLatitude;
    @Column(name="origin_longitude",nullable=false,precision=10,scale=7) private BigDecimal originLongitude;
    @Column(name="tier1_km",nullable=false,precision=10,scale=2) private BigDecimal firstLimitKm;
    @Column(name="tier2_km",nullable=false,precision=10,scale=2) private BigDecimal secondLimitKm;
    @Column(name="tier1_fee",nullable=false,precision=18,scale=2) private BigDecimal firstFee;
    @Column(name="tier2_fee",nullable=false,precision=18,scale=2) private BigDecimal secondFee;
    @Column(name="far_fee",nullable=false,precision=18,scale=2) private BigDecimal fallbackFee;
    @Column(name="free_quantity",nullable=false) private int freeQuantity;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "province_id") private Province originProvince;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "ward_id") private Ward originWard;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "updated_by_user_id") private User updatedBy;
}
