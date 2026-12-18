package com.example.demodatn.repository.donhang;

import com.example.demodatn.entity.donhang.PosHeldItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// Repository truy vấn cơ sở dữ liệu cho PosHeldItemRepository
public interface PosHeldItemRepository extends JpaRepository<PosHeldItem,Long> {
    boolean existsByVariant_Id(Integer variantId);

    @Query("select hi.variant.id as variantId, coalesce(sum(hi.quantity), 0) as quantity from PosHeldItem hi join hi.held h where h.expiresAt > :now group by hi.variant.id")
    List<Map<String, Object>> sumActiveReservedByVariant(@Param("now") LocalDateTime now);

    @Query("select coalesce(sum(hi.quantity), 0) from PosHeldItem hi join hi.held h where h.expiresAt > :now and hi.variant.id = :variantId")
    int sumActiveReservedForVariant(@Param("variantId") Integer variantId, @Param("now") LocalDateTime now);

    @Query("select coalesce(sum(hi.quantity), 0) from PosHeldItem hi join hi.held h where h.expiresAt > :now and hi.variant.id = :variantId and (:excludeHoldId is null or h.id <> :excludeHoldId)")
    int sumActiveReservedForVariantExcludingHold(@Param("variantId") Integer variantId, @Param("now") LocalDateTime now, @Param("excludeHoldId") Long excludeHoldId);
}
