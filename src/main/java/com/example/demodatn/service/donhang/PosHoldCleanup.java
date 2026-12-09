package com.example.demodatn.service.donhang;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;

@Component @RequiredArgsConstructor
public class PosHoldCleanup {
    private final PosHoldService holds;
    private final PosStockReservationService stockReservations;
    @Scheduled(fixedDelayString="${shop.pos.hold.cleanup-interval:PT5M}")
    public void run(){
        var result = holds.cleanupAndCollectVariants();
        if (!result.affectedVariants().isEmpty()) {
            stockReservations.notifyVariantsChanged(result.affectedVariants());
        }
    }
}
