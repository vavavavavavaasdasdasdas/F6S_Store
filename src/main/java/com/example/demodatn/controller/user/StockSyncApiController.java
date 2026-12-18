package com.example.demodatn.controller.user;

import com.example.demodatn.service.donhang.PosStockReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

// Controller xử lý yêu cầu web cho StockSyncApiController
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockSyncApiController {

    private final PosStockReservationService stockReservationService;

    // Xử lý chức năng stream (URL: /stream)
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return stockReservationService.subscribe();
    }

    // Xử lý chức năng stock (URL: /products/{productId})
    @GetMapping("/products/{productId}")
    public ResponseEntity<Map<String, Object>> productStock(@PathVariable Integer productId) {
        return ResponseEntity.ok(stockReservationService.productStockSnapshot(productId));
    }
}
