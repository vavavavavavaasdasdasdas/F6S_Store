package com.example.demodatn.service.donhang;

import com.example.demodatn.entity.donhang.Province;
import com.example.demodatn.entity.donhang.Ward;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Service xử lý logic nghiệp vụ cho GhnService
@Slf4j
@Service
public class GhnService {

    // Kho mặc định: Cao đẳng FPT Polytechnic, Trịnh Văn Bô, Phường Phương Canh, Quận Nam Từ Liêm, Hà Nội
    private static final int HANOI_NAM_TU_LIEM_DISTRICT_ID = 3440;
    private static final String PHUONG_CANH_WARD_CODE = "13010";

    // Các tỉnh đồng bằng Bắc Bộ lân cận Hà Nội (bán kính gần)
    private static final Set<String> NEAR_HANOI_PROVINCE_CODES = Set.of("19", "24", "25", "31", "33", "37");
    // Bắc Trung Bộ (Thanh Hóa, Nghệ An, Hà Tĩnh)
    private static final Set<String> NORTH_CENTRAL_PROVINCE_CODES = Set.of("38", "40", "42");
    // TP. Hồ Chí Minh & Đông Nam Bộ (TP.HCM, Đồng Nai, Tây Ninh/Bình Dương/Bà Rịa - Vũng Tàu)
    private static final Set<String> SOUTHEAST_PROVINCE_CODES = Set.of("75", "79", "80");

    @Value("${shipping.ghn.enabled:false}")
    private boolean enabled;

    @Value("${shipping.ghn.base-url:https://dev-online-gateway.ghn.vn/shiip/public-api}")
    private String baseUrl;

    @Value("${shipping.ghn.api-url:https://dev-online-gateway.ghn.vn/shiip/public-api/v2/shipping-order/fee}")
    private String apiUrl;

    @Value("${shipping.ghn.token:}")
    private String token;

    @Value("${shipping.ghn.shop-id:0}")
    private int shopId;

    @Value("${shipping.ghn.from-district-id:" + HANOI_NAM_TU_LIEM_DISTRICT_ID + "}")
    private int fromDistrictId = HANOI_NAM_TU_LIEM_DISTRICT_ID;

    @Value("${shipping.ghn.from-ward-code:" + PHUONG_CANH_WARD_CODE + "}")
    private String fromWardCode = PHUONG_CANH_WARD_CODE;

    @Value("${shipping.ghn.default-fee:22000}")
    private BigDecimal defaultFee;

    private final RestTemplate restTemplate;
    private final Map<String, Integer> provinceIdCache = new ConcurrentHashMap<>();
    private final Map<String, GhnDestination> destinationCache = new ConcurrentHashMap<>();
    private volatile boolean provincesLoaded = false;
    private volatile String unauthorizedToken = null;

    public GhnService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2500);
        factory.setReadTimeout(3500);
        this.restTemplate = new RestTemplate(factory);
    }

    // Kiểm tra trạng thái enabled
    public boolean isEnabled() {
        return enabled;
    }

    public record GhnFeeQuote(BigDecimal fee, String serviceName, String description) {}
    private record GhnDestination(int districtId, String wardCode) {}

    // Tính toán fee
    public GhnFeeQuote calculateFee(Ward ward, int quantity, BigDecimal orderValue) {
        Province province = ward != null ? ward.getProvince() : null;
        return calculateFee(province, ward, null, quantity, orderValue);
    }

    // Tính toán fee
    public GhnFeeQuote calculateFee(Province province, Ward ward, BigDecimal distanceKm, int quantity, BigDecimal orderValue) {
        if (!enabled) {
            BigDecimal fallback = defaultFee != null ? defaultFee : BigDecimal.ZERO;
            return new GhnFeeQuote(fallback, "Phí vận chuyển do đơn vị vận chuyển tính và thu riêng", "Phí chuẩn GHN");
        }

        Province targetProvince = province != null ? province : (ward != null ? ward.getProvince() : null);
        if (targetProvince == null) {
            return new GhnFeeQuote(BigDecimal.ZERO, "Giao Hàng Nhanh (GHN Express)", "Chọn địa chỉ nhận hàng để tính phí GHN");
        }

        int safeQty = Math.max(1, quantity);
        int weight = safeQty * 800; // 800g / đôi giày
        int height = Math.min(60, safeQty * 12);
        int length = 32;
        int width = 22;

        // 1. Thử gọi trực tiếp API Giao Hàng Nhanh v2 nếu có Token hợp lệ
        if (canCallLiveApi()) {
            try {
                GhnDestination dest = resolveDestination(targetProvince, ward);
                if (dest != null) {
                    HttpHeaders headers = ghnHeaders();
                    Map<String, Object> body = new HashMap<>();
                    body.put("service_type_id", 2);
                    body.put("from_district_id", fromDistrictId > 0 ? fromDistrictId : HANOI_NAM_TU_LIEM_DISTRICT_ID);
                    if (fromWardCode != null && !fromWardCode.isBlank()) {
                        body.put("from_ward_code", fromWardCode.trim());
                    }
                    body.put("to_district_id", dest.districtId());
                    if (dest.wardCode() != null && !dest.wardCode().isBlank()) {
                        body.put("to_ward_code", dest.wardCode());
                    }
                    body.put("weight", weight);
                    body.put("length", length);
                    body.put("width", width);
                    body.put("height", height);
                    if (orderValue != null && orderValue.compareTo(BigDecimal.ZERO) > 0) {
                        body.put("insurance_value", Math.min(orderValue.longValue(), 5000000L));
                    }

                    ResponseEntity<Map> response = restTemplate.postForEntity(apiUrl, new HttpEntity<>(body, headers), Map.class);
                    if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                        Map<?, ?> resBody = response.getBody();
                        if ("200".equals(String.valueOf(resBody.get("code")))) {
                            Map<?, ?> data = (Map<?, ?>) resBody.get("data");
                            if (data != null && data.get("total") != null) {
                                long totalFee = Long.parseLong(String.valueOf(data.get("total")));
                                log.info("GHN API fee={} VND from Nam Tu Liem (Ha Noi) to {}, {}",
                                        totalFee, ward != null ? ward.getName() : "", targetProvince.getName());
                                return new GhnFeeQuote(BigDecimal.valueOf(totalFee),
                                        "Giao Hàng Nhanh (GHN Express)",
                                        "Tính phí trực tiếp qua GHN API từ Trịnh Văn Bô, Hà Nội");
                            }
                        }
                    }
                }
            } catch (HttpClientErrorException.Unauthorized e) {
                unauthorizedToken = token;
                log.warn("GHN Token không hợp lệ hoặc đã hết hạn (401). Chuyển sang biểu phí GHN Express chuẩn từ kho Hà Nội.");
            } catch (Exception e) {
                log.warn("Không kết nối được GHN API ({}). Áp dụng biểu phí GHN Express chuẩn từ kho Hà Nội.", e.getMessage());
            }
        }

        // 2. Biểu phí chuẩn GHN Express xuất phát từ Cao đẳng FPT Polytechnic, Trịnh Văn Bô, Nam Từ Liêm, Hà Nội
        BigDecimal tariffFee = calculateHanoiStandardTariff(targetProvince, distanceKm, safeQty);
        return new GhnFeeQuote(tariffFee, "Giao Hàng Nhanh (GHN Express)",
                "Biểu phí GHN Express từ kho Trịnh Văn Bô, Nam Từ Liêm, Hà Nội");
    }

    static BigDecimal calculateHanoiStandardTariff(Province province, BigDecimal distanceKm, int quantity) {
        if (province == null) {
            return BigDecimal.ZERO;
        }
        String adminCode = province.getAdministrativeCode() != null ? province.getAdministrativeCode().trim() : "";
        String normName = AddressDirectory.normalizedName(province.getName());
        String regionCode = (province.getRegion() != null && province.getRegion().getCode() != null)
                ? province.getRegion().getCode().trim().toUpperCase()
                : "";

        int extraPairs = Math.max(0, quantity - 1);
        long baseFee;
        long extraPerPair;

        // 1. Nội tỉnh Hà Nội (Kho tại Trịnh Văn Bô, Nam Từ Liêm, Hà Nội)
        if ("01".equals(adminCode) || "ha noi".equals(normName)) {
            if (distanceKm != null && distanceKm.compareTo(BigDecimal.valueOf(15)) <= 0) {
                baseFee = 18000L; // Nội thành / gần kho Nam Từ Liêm (<= 15km)
            } else {
                baseFee = 22000L; // Ngoại thành Hà Nội (> 15km hoặc chưa xác định tọa độ phường)
            }
            extraPerPair = 2500L;
        }
        // 2. Các tỉnh lân cận Hà Nội (Bắc Ninh, Hưng Yên, Vĩnh Phúc/Phú Thọ, Hà Nam/Ninh Bình, Thái Nguyên, Hải Dương/Hải Phòng hoặc <= 80km)
        else if (NEAR_HANOI_PROVINCE_CODES.contains(adminCode)
                || (("BAC".equals(regionCode) || "MIEN_BAC".equals(regionCode))
                    && distanceKm != null && distanceKm.compareTo(BigDecimal.valueOf(80)) <= 0)) {
            baseFee = 25000L;
            extraPerPair = 3000L;
        }
        // 3. Các tỉnh Miền Bắc còn lại (Quảng Ninh, Lạng Sơn, Lào Cai, Sơn La, Điện Biên, Cao Bằng...)
        else if ("BAC".equals(regionCode) || "MIEN_BAC".equals(regionCode)) {
            baseFee = 30000L;
            extraPerPair = 3500L;
        }
        // 4. Bắc Trung Bộ (Thanh Hóa, Nghệ An, Hà Tĩnh hoặc Miền Trung <= 350km)
        else if (NORTH_CENTRAL_PROVINCE_CODES.contains(adminCode)
                || (("TRUNG".equals(regionCode) || "MIEN_TRUNG".equals(regionCode))
                    && distanceKm != null && distanceKm.compareTo(BigDecimal.valueOf(350)) <= 0)) {
            baseFee = 34000L;
            extraPerPair = 4000L;
        }
        // 5. Trung & Nam Trung Bộ / Tây Nguyên (Huế, Đà Nẵng, Khánh Hòa, Đắk Lắk, Lâm Đồng...)
        else if ("TRUNG".equals(regionCode) || "MIEN_TRUNG".equals(regionCode)) {
            baseFee = 38000L;
            extraPerPair = 4500L;
        }
        // 6. TP. Hồ Chí Minh & Đông Nam Bộ
        else if (SOUTHEAST_PROVINCE_CODES.contains(adminCode) || normName.contains("ho chi minh")) {
            baseFee = 42000L;
            extraPerPair = 5000L;
        }
        // 7. Tây Nam Bộ / Đồng bằng sông Cửu Long (Cần Thơ, An Giang, Cà Mau...)
        else {
            baseFee = 45000L;
            extraPerPair = 5000L;
        }

        return BigDecimal.valueOf(baseFee + extraPairs * extraPerPair);
    }

    // Kiểm tra quyền/điều kiện call live api
    private boolean canCallLiveApi() {
        return token != null && !token.isBlank() && !token.equals(unauthorizedToken) && apiUrl != null && !apiUrl.isBlank();
    }

    // Xử lý chức năng headers
    private HttpHeaders ghnHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Token", token.trim());
        if (shopId > 0) {
            headers.set("ShopId", String.valueOf(shopId));
        }
        return headers;
    }

    // Xử lý chức năng data root
    private String masterDataRoot() {
        if (baseUrl != null && !baseUrl.isBlank()) {
            return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        }
        int idx = apiUrl.indexOf("/v2/");
        return idx > 0 ? apiUrl.substring(0, idx) : "https://dev-online-gateway.ghn.vn/shiip/public-api";
    }

    // Xử lý chức năng provinces loaded
    @SuppressWarnings("unchecked")
    private synchronized void ensureProvincesLoaded() {
        if (provincesLoaded) return;
        ResponseEntity<Map> resp = restTemplate.exchange(
                masterDataRoot() + "/master-data/province",
                HttpMethod.GET,
                new HttpEntity<>(ghnHeaders()),
                Map.class
        );
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            Object dataObj = resp.getBody().get("data");
            if (dataObj instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m && m.get("ProvinceID") != null) {
                        int pid = Integer.parseInt(String.valueOf(m.get("ProvinceID")));
                        if (m.get("ProvinceName") != null) {
                            provinceIdCache.put(AddressDirectory.normalizedName(String.valueOf(m.get("ProvinceName"))), pid);
                        }
                        Object ext = m.get("NameExtension");
                        if (ext instanceof List<?> aliases) {
                            for (Object alias : aliases) {
                                if (alias != null) {
                                    String key = AddressDirectory.normalizedName(String.valueOf(alias));
                                    if (!key.isBlank()) provinceIdCache.putIfAbsent(key, pid);
                                }
                            }
                        }
                    }
                }
                provincesLoaded = true;
            }
        }
    }

    // Xử lý chức năng destination
    private GhnDestination resolveDestination(Province province, Ward ward) {
        String cacheKey = province.getId() + ":" + (ward != null ? ward.getId() : 0);
        GhnDestination cached = destinationCache.get(cacheKey);
        if (cached != null) return cached;

        ensureProvincesLoaded();
        Integer ghnProvinceId = provinceIdCache.get(AddressDirectory.normalizedName(province.getName()));
        if (ghnProvinceId == null) return null;

        ResponseEntity<Map> distResp = restTemplate.postForEntity(
                masterDataRoot() + "/master-data/district",
                new HttpEntity<>(Map.of("province_id", ghnProvinceId), ghnHeaders()),
                Map.class
        );
        if (!distResp.getStatusCode().is2xxSuccessful() || distResp.getBody() == null) return null;
        Object distData = distResp.getBody().get("data");
        if (!(distData instanceof List<?> districts) || districts.isEmpty()) return null;

        String targetWardNorm = ward != null ? AddressDirectory.normalizedName(ward.getName()) : "";
        Integer fallbackDistrictId = null;
        String fallbackWardCode = null;

        for (Object dObj : districts) {
            if (!(dObj instanceof Map<?, ?> dm) || dm.get("DistrictID") == null) continue;
            int districtId = Integer.parseInt(String.valueOf(dm.get("DistrictID")));
            if (fallbackDistrictId == null) fallbackDistrictId = districtId;

            if (!targetWardNorm.isBlank() || fallbackWardCode == null) {
                try {
                    ResponseEntity<Map> wardResp = restTemplate.exchange(
                            masterDataRoot() + "/master-data/ward?district_id=" + districtId,
                            HttpMethod.GET,
                            new HttpEntity<>(ghnHeaders()),
                            Map.class
                    );
                    Object wardData = wardResp.getBody() != null ? wardResp.getBody().get("data") : null;
                    if (wardData instanceof List<?> wards) {
                        for (Object wObj : wards) {
                            if (!(wObj instanceof Map<?, ?> wm) || wm.get("WardCode") == null) continue;
                            String wCode = String.valueOf(wm.get("WardCode"));
                            if (fallbackWardCode == null) {
                                fallbackDistrictId = districtId;
                                fallbackWardCode = wCode;
                            }
                            if (!targetWardNorm.isBlank() && wm.get("WardName") != null) {
                                String ghnWardNorm = AddressDirectory.normalizedName(String.valueOf(wm.get("WardName")));
                                if (targetWardNorm.equals(ghnWardNorm)) {
                                    GhnDestination exact = new GhnDestination(districtId, wCode);
                                    destinationCache.put(cacheKey, exact);
                                    return exact;
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            if (targetWardNorm.isBlank() && fallbackWardCode != null) {
                break;
            }
        }

        if (fallbackDistrictId == null) return null;
        GhnDestination resolved = new GhnDestination(fallbackDistrictId, fallbackWardCode);
        destinationCache.put(cacheKey, resolved);
        return resolved;
    }
}
