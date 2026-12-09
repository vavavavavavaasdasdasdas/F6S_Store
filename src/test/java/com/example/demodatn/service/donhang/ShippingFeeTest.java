package com.example.demodatn.service.donhang;

import com.example.demodatn.dto.donhang.*;
import com.example.demodatn.entity.donhang.*;
import com.example.demodatn.repository.donhang.ShippingSettingsRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShippingFeeTest {
    BigDecimal n(String s){return new BigDecimal(s);}
    ShippingSettings settings(){var s=new ShippingSettings();s.setOriginLatitude(n("21.03801"));s.setOriginLongitude(n("105.7469"));s.setFirstLimitKm(n("30"));s.setSecondLimitKm(n("50"));s.setFirstFee(n("25000"));s.setSecondFee(n("35000"));s.setFallbackFee(n("55000"));s.setFreeQuantity(2);return s;}
    @Test void configuredBoundariesAndMissingPoint(){
        var s=settings();String[][] cases={{"0","25000"},{"14.9","25000"},{"15","25000"},{"29.99","25000"},{"30","25000"},{"30.01","35000"},{"49.99","35000"},{"50","35000"},{"50.01","55000"},{"500","55000"}};
        for(var c:cases)assertEquals(0,n(c[1]).compareTo(ShippingFeeService.tier(s,n(c[0]))),Arrays.toString(c));
        assertEquals(n("55000"),ShippingFeeService.tier(s,null));assertThrows(IllegalArgumentException.class,()->ShippingFeeService.tier(s,n("-1")));
        System.out.println("GD16 FEE boundaries="+Arrays.deepToString(cases)+" missing coordinates=55000");
    }
    @Test void configurationRejectsUnrepresentableDistancesAndFractionalDong(){
        var repo=mock(ShippingSettingsRepository.class);
        try(var validation=Validation.buildDefaultValidatorFactory()){
            var service=new ShippingFeeService(repo,mock(AddressDirectory.class),mock(GeocodingService.class),validation.getValidator());
            var f=new ShippingSettingsForm();org.springframework.beans.BeanUtils.copyProperties(settings(),f);f.setOriginAddress("Kho thử");
            f.setFirstLimitKm(n("0.001"));f.setSecondLimitKm(n("0.002"));assertThrows(com.example.demodatn.exception.PeopleValidationException.class,()->service.update(f));
            f.setFirstLimitKm(n("30"));f.setSecondLimitKm(n("50"));f.setFirstFee(n("25000.5"));assertThrows(com.example.demodatn.exception.PeopleValidationException.class,()->service.update(f));
            verifyNoInteractions(repo);
        }
    }
    @Test void haversineKnownDistanceAndInvalidCoordinates(){
        assertEquals(n("0.00"),ShippingFeeService.haversine(n("21"),n("105"),n("21"),n("105")));
        assertEquals(n("111.20"),ShippingFeeService.haversine(n("0"),n("0"),n("1"),n("0")));
        assertThrows(IllegalArgumentException.class,()->ShippingFeeService.haversine(n("91"),n("0"),n("1"),n("0")));
    }
    @Test void freeQuantityCountsUnitsAndManualPinOverridesWardCenter(){
        var repo=mock(ShippingSettingsRepository.class);when(repo.findById(1)).thenReturn(Optional.of(settings()));
        var directory=mock(AddressDirectory.class);var geocoder=mock(GeocodingService.class);
        var p=new Province();p.setId(1);p.setName("Hà Nội");p.setAdministrativeCode("01");var w=new Ward();w.setId(2);w.setProvince(p);w.setName("Phường Tây Tựu");w.setCode("00622");w.setLatitude(n("10"));w.setLongitude(n("105"));
        when(directory.requireWard(1,2)).thenReturn(w);
        try(var validation=Validation.buildDefaultValidatorFactory()){
            var service=new ShippingFeeService(repo,directory,geocoder,validation.getValidator());
            var f=new DeliveryAddressForm();f.setProvinceId(1);f.setWardId(2);f.setStreetAddress("Số 12, đường Nguyễn Huệ");f.setLatitude(n("21.03801"));f.setLongitude(n("105.7469"));f.setCoordinateSource("GPS");
            var q=service.quote(f,1,false,"test");assertEquals(java.math.BigDecimal.ZERO,q.shippingFee());assertEquals(n("0.00"),q.distanceKm());assertEquals("GPS",q.coordinateSource());assertTrue(q.note().contains("đơn vị vận chuyển"));
            q=service.quote(f,2,false,"test");assertEquals(0,q.shippingFee().signum());
            var item=new CartItemDto();item.setQuantity(2);assertEquals(2,ShippingFeeService.quantity(List.of(item)));item.setQuantity(1);assertEquals(2,ShippingFeeService.quantity(List.of(item,item)));
            f.setLatitude(null);f.setLongitude(null);f.setCoordinateSource(null);q=service.quote(f,1,false,"test");assertEquals("TAM_PHUONG_XA",q.coordinateSource());assertEquals(java.math.BigDecimal.ZERO,q.shippingFee());
            w.setLatitude(null);w.setLongitude(null);q=service.quote(f,1,false,"test");assertNull(q.distanceKm());assertTrue(q.note().contains("đơn vị vận chuyển"));assertEquals(java.math.BigDecimal.ZERO,q.shippingFee());verifyNoInteractions(geocoder);
        }
    }

    private Province province(String code, String name, String regionCode) {
        var r = new ShippingRegion(); r.setCode(regionCode); r.setName(regionCode);
        var p = new Province(); p.setAdministrativeCode(code); p.setName(name); p.setRegion(r);
        return p;
    }

    @Test void ghnHanoiTariffScalesByDistanceRegionAndQuantityAndOnlyPendingOrderCanCancel() {
        var hanoi = province("01", "Hà Nội", "BAC");
        var bacNinh = province("24", "Bắc Ninh", "BAC");
        var quangNinh = province("22", "Quảng Ninh", "BAC");
        var daNang = province("48", "Đà Nẵng", "TRUNG");
        var hcm = province("79", "Hồ Chí Minh", "NAM");

        assertEquals(n("18000"), GhnService.calculateHanoiStandardTariff(hanoi, n("5.0"), 1));
        assertEquals(n("22000"), GhnService.calculateHanoiStandardTariff(hanoi, n("25.0"), 1));
        assertEquals(n("25000"), GhnService.calculateHanoiStandardTariff(bacNinh, n("35.0"), 1));
        assertEquals(n("30000"), GhnService.calculateHanoiStandardTariff(quangNinh, n("130.0"), 1));
        assertEquals(n("38000"), GhnService.calculateHanoiStandardTariff(daNang, n("610.0"), 1));
        assertEquals(n("42000"), GhnService.calculateHanoiStandardTariff(hcm, n("1140.0"), 1));
        assertTrue(GhnService.calculateHanoiStandardTariff(hcm, null, 1)
                .compareTo(GhnService.calculateHanoiStandardTariff(bacNinh, null, 1)) > 0);
        // 6 pairs (> 5) allowed and adds weight surcharge
        assertEquals(n("40000"), GhnService.calculateHanoiStandardTariff(bacNinh, n("35.0"), 6));

        var statusService = new OrderStatusService(null, null, null, null, null, null, null);
        var order = new com.example.demodatn.entity.donhang.Order();
        order.setOrderType("ONLINE");
        order.setStatus("PENDING");
        assertTrue(statusService.canCustomerCancel(order));
        for (String st : List.of("CONFIRMED", "PREPARING", "SHIPPING", "DELIVERED", "CANCELLED")) {
            order.setStatus(st);
            assertFalse(statusService.canCustomerCancel(order), "Must not allow customer cancel at " + st);
        }
    }

    @Test void freeShipAppliesOnlyWhenOrderExceedsThreeMillion() {
        assertFalse(ShippingFeeService.isFreeShipEligible(null));
        assertFalse(ShippingFeeService.isFreeShipEligible(n("0")));
        assertFalse(ShippingFeeService.isFreeShipEligible(n("2999999")));
        assertFalse(ShippingFeeService.isFreeShipEligible(n("3000000")));
        assertTrue(ShippingFeeService.isFreeShipEligible(n("3000001")));
        assertTrue(ShippingFeeService.isFreeShipEligible(n("4500000")));

        var repo = mock(ShippingSettingsRepository.class);
        when(repo.findById(1)).thenReturn(Optional.of(settings()));
        var directory = mock(AddressDirectory.class);
        var ghn = mock(GhnService.class);
        var bacNinh = province("24", "Bắc Ninh", "BAC");
        bacNinh.setId(2);
        var ward = new Ward();
        ward.setId(10);
        ward.setProvince(bacNinh);
        ward.setName("Phường Võ Cường");
        ward.setCode("07900");
        when(directory.requireWard(2, 10)).thenReturn(ward);
        when(ghn.calculateFee(any(), any(), any(), anyInt(), any()))
                .thenReturn(new GhnService.GhnFeeQuote(n("25000"), "Giao Hàng Nhanh (GHN Express)", "Tariff"));

        try (var validation = Validation.buildDefaultValidatorFactory()) {
            var service = new ShippingFeeService(repo, directory, mock(GeocodingService.class), validation.getValidator(), ghn);
            var form = new DeliveryAddressForm();
            form.setProvinceId(2);
            form.setWardId(10);
            form.setStreetAddress("Số 10 Lý Thái Tổ");

            var under3M = service.quote(form, 2, n("3000000"), false, "test");
            assertFalse(under3M.freeShip());
            assertEquals(0, n("25000").compareTo(under3M.shippingFee()));

            var over3M = service.quote(form, 2, n("3000001"), false, "test");
            assertTrue(over3M.freeShip());
            assertEquals(0, BigDecimal.ZERO.compareTo(over3M.shippingFee()));
        }
    }
}
