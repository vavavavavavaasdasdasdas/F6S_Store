package com.example.demodatn.service.donhang;
import com.example.demodatn.entity.donhang.*;
import com.example.demodatn.repository.donhang.*;
import com.example.demodatn.util.VietnameseText;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
// Service xử lý logic nghiệp vụ cho AddressDirectory
@Service @RequiredArgsConstructor
public class AddressDirectory {
    private final ProvinceRepository provinces;
    private final WardRepository wards;
    private final JdbcTemplate jdbc;
    // Xử lý chức năng province
    public Province province(Integer provinceId){return provinceId==null?null:provinces.findById(provinceId).orElse(null);}
    // Xử lý chức năng wards
    public List<Ward> wards(Integer provinceId){return provinceId==null?List.of():wards.findByProvince_IdOrderByNameAsc(provinceId);}
    // Xử lý chức năng ward
    public Ward requireWard(Integer provinceId,Integer wardId){
        if(provinceId==null)throw new IllegalArgumentException("Vui lòng chọn Tỉnh/Thành phố.");
        if(wardId==null)throw new IllegalArgumentException("Vui lòng chọn Phường/Xã.");
        var ward=wards.findById(wardId).orElseThrow(()->new IllegalArgumentException("Phường/Xã không hợp lệ."));
        if(!ward.getProvince().getId().equals(provinceId))throw new IllegalArgumentException("Phường/Xã không thuộc Tỉnh/Thành phố đã chọn.");
        return ward;
    }
    // Xử lý chức năng name
    public static String normalizedName(String raw){return VietnameseText.fold(raw).replaceFirst("^(thanh pho|tinh|phuong|xa|dac khu|tp)\\s+","");}
    // Xử lý chức năng province
    public Province matchProvince(String raw){
        String key=normalizedName(raw);if(key.isBlank())return null;
        var names=jdbc.queryForList("SELECT province_id,name FROM legacy_province_names");
        var ids=names.stream().filter(row->normalizedName(String.valueOf(row.get("name"))).equals(key)).map(row->((Number)row.get("province_id")).intValue()).distinct().toList();
        return ids.size()==1?provinces.findById(ids.get(0)).orElse(null):null;
    }
    // Xử lý chức năng ward
    public Ward matchWard(Province province,String raw){
        if(province==null)return null;String key=normalizedName(raw);
        var matches=wards(province.getId()).stream().filter(w->normalizedName(w.getName()).equals(key)).toList();
        return matches.size()==1?matches.get(0):null;
    }
}
