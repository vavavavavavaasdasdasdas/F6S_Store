package com.example.demodatn.service.sanpham;
import com.example.demodatn.service.sanpham.ProductSalePolicy;
import com.example.demodatn.entity.sanpham.Product;
import com.example.demodatn.entity.sanpham.ProductVariant;
import com.example.demodatn.repository.sanpham.ProductRepository;
import com.example.demodatn.repository.sanpham.ProductVariantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

// Service xử lý logic nghiệp vụ cho ProductService
@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;

    // Lấy dữ liệu all products
    public List<Product> getAllProducts() {
        return productRepository.findByStatusTrue().stream().filter(ProductSalePolicy::isSelling).toList();
    }

    // Lấy dữ liệu product by id
    public Product getProductById(Integer id) {
        return productRepository.findById(id).orElse(null);
    }

    // Lấy dữ liệu variants by product id
    public List<ProductVariant> getVariantsByProductId(Integer productId) {
        // We might need a custom query, let's just fetch all and filter for simplicity if repo method is missing
        return productVariantRepository.findByProduct_IdAndStatusTrue(productId).stream().filter(ProductSalePolicy::isSelling).toList();
    }

    // Lấy dữ liệu variant by id
    public ProductVariant getVariantById(Integer variantId) {
        return productVariantRepository.findById(variantId).orElse(null);
    }
}
