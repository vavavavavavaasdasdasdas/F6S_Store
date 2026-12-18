package com.example.demodatn.repository.donhang;
import com.example.demodatn.entity.donhang.ShippingSettings;
import org.springframework.data.jpa.repository.JpaRepository;
// Repository truy vấn cơ sở dữ liệu cho ShippingSettingsRepository
public interface ShippingSettingsRepository extends JpaRepository<ShippingSettings,Integer> {}
