package com.example.demodatn.entity.sanpham;
import com.example.demodatn.util.ProductMedia;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

// Entity ánh xạ bảng dữ liệu ProductImage (bảng: product_images)
@Entity
@Table(name="product_images")
@Getter @Setter
public class ProductImage {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false)
    @JoinColumn(name="product_id", nullable=false)
    private Product product;
    @Column(name="image_path", nullable=false, length=2048, columnDefinition="nvarchar(2048)")
    @org.hibernate.annotations.Nationalized private String path;
    @Column(name="sort_order", nullable=false)
    private int position;
    @Column(name="is_main", nullable=false)
    private boolean main;
    // Lấy dữ liệu display path
    public String getDisplayPath() { return ProductMedia.source(path); }
}
