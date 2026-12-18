package com.example.demodatn.entity.sanpham;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
// Entity ánh xạ bảng dữ liệu ProductReview (bảng: reviews)
@org.hibernate.annotations.DynamicUpdate
@Entity @Table(name="reviews") @Getter @Setter
public class ProductReview {
 // Lấy dữ liệu masked customer name
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @Column(name="code",length=20,nullable=false,insertable=false,updatable=false) @org.hibernate.annotations.Generated(event=org.hibernate.generator.EventType.INSERT) private String code;
 @ManyToOne(optional=false) @JoinColumn(name="product_id",nullable=false) private Product product;
 @ManyToOne(optional=false) @JoinColumn(name="customer_id",nullable=false) private com.example.demodatn.entity.khachhang.Customer customer;
 @ManyToOne(optional=false) @JoinColumn(name="order_id",nullable=false) private com.example.demodatn.entity.donhang.Order order;
 @Column(name="rating",nullable=false) private Integer stars;
 @org.hibernate.annotations.Nationalized @Column(name="content",nullable=false,length=1000) private String content;
 @Column(name="visible",nullable=false) private boolean visible=true;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
 @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt;
 public String getMaskedCustomerName(){String name=customer.getFullName();return name==null||name.isBlank()?"Khách hàng":name.substring(0,name.offsetByCodePoints(0,1))+"***";}
}
