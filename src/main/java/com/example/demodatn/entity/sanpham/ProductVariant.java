package com.example.demodatn.entity.sanpham;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

// Entity ánh xạ bảng dữ liệu ProductVariant (bảng: product_variants)
@Entity
@Table(name = "product_variants")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductVariant {
    @Column(name="code",length=20,nullable=false,insertable=false,updatable=false)
    @org.hibernate.annotations.Generated(event=org.hibernate.generator.EventType.INSERT)
    private String code;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne
    @JoinColumn(name = "size_id")
    private Size size;

    @ManyToOne(optional = false)
    @JoinColumn(name = "material_id", nullable = false)
    private Material material;

    @ManyToOne(optional = false)
    @JoinColumn(name = "color_id", nullable = false)
    private Color color;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sole_id", nullable = false)
    private Sole sole;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer quantity = 0;

    private Boolean status = true;
    // Lấy dữ liệu ma
    public String getMa() { return code; }
    // Lấy dữ liệu color name
    public String getColorName() { return color != null ? color.getName() : ""; }
    // Lấy dữ liệu color hex code
    public String getColorHexCode() { return color != null ? color.getHexCode() : ""; }
    // Lấy dữ liệu size value
    public String getSizeValue() { return size != null ? size.getSizeValue() : ""; }
    // Lấy dữ liệu material name
    public String getMaterialName() { return material != null ? material.getName() : ""; }
    // Lấy dữ liệu sole name
    public String getSoleName() { return sole != null ? sole.getName() : ""; }
}
