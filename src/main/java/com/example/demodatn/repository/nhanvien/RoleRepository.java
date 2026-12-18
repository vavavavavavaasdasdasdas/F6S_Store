package com.example.demodatn.repository.nhanvien;
import com.example.demodatn.entity.nhanvien.Role;
import org.springframework.data.jpa.repository.JpaRepository;

// Repository truy vấn cơ sở dữ liệu cho RoleRepository
public interface RoleRepository extends JpaRepository<Role, Integer> {
    Role findByName(String name);
}
