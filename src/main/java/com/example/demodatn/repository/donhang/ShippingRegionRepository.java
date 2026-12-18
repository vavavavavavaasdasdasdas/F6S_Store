package com.example.demodatn.repository.donhang;
import com.example.demodatn.entity.donhang.ShippingRegion;
import org.springframework.data.jpa.repository.JpaRepository;
// Repository truy vấn cơ sở dữ liệu cho ShippingRegionRepository
public interface ShippingRegionRepository extends JpaRepository<ShippingRegion,String> {  }
