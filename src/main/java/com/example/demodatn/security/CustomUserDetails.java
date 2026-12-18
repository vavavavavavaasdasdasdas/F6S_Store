package com.example.demodatn.security;
import com.example.demodatn.entity.nhanvien.User;
import lombok.AllArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

// Lớp xử lý chức năng: CustomUserDetails
@AllArgsConstructor
public class CustomUserDetails implements UserDetails {

    private final User user;
    private final boolean profileEnabled;

    // Kiểm tra trạng thái must change password
    public boolean isMustChangePassword() { return Boolean.TRUE.equals(user.getMustChangePassword()); }

    // Lấy dữ liệu user id
    public Integer getUserId() { return user.getId(); }

    // Lấy dữ liệu authorities
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.singleton(new SimpleGrantedAuthority(user.getRole().getName()));
    }

    // Lấy dữ liệu password
    @Override
    public String getPassword() {
        return user.getPassword();
    }

    // Lấy dữ liệu username
    @Override
    public String getUsername() {
        return user.getUsername();
    }

    // Kiểm tra trạng thái account non expired
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    // Kiểm tra trạng thái account non locked
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    // Kiểm tra trạng thái credentials non expired
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    // Kiểm tra trạng thái enabled
    @Override
    public boolean isEnabled() {
        return Boolean.TRUE.equals(user.getStatus()) && profileEnabled;
    }
}
