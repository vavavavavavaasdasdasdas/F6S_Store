package com.example.demodatn.service.khuyenmai;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Service xử lý logic nghiệp vụ cho DiscountExpiryJob
@Component
@RequiredArgsConstructor
public class DiscountExpiryJob {
    private final DiscountAdminService discounts;

    // Xử lý chức năng run
    @Scheduled(fixedDelayString = "${shop.discount.expiry-interval:PT1M}", initialDelayString = "PT5S")
    public void run() {
        discounts.deactivateExpired();
    }
}
