package com.example.demodatn.dto.nhanvien;
import com.example.demodatn.util.PasswordPolicy;

import jakarta.validation.constraints.*;
import lombok.Data;

// DTO truyền dữ liệu giữa các tầng cho EmployeeDto
@Data
public class EmployeeDto {
    private Integer id;
    @Pattern(regexp="(?:|[A-Za-z0-9_-]{1,20})",message="Mã gồm tối đa 20 chữ, số, dấu - hoặc _.")
    private String employeeCode;
    @NotBlank(message="Nhập họ tên.") @Size(max=100,message="Họ tên tối đa 100 ký tự.")
    private String fullName;
    @NotBlank(message="Nhập số điện thoại.")
    @Pattern(regexp="(?:0[0-9]{9}|\\+84[0-9]{9})",message="SĐT gồm 10 số bắt đầu bằng 0 hoặc +84 và 9 số.")
    private String phone;
    @NotBlank(message="Nhập thư điện tử.") @Email(message="Thư điện tử không hợp lệ.") @Size(max=100,message="Thư điện tử tối đa 100 ký tự.")
    private String email;
    @Size(max=255,message="Địa chỉ tối đa 255 ký tự.") private String address;
    @NotBlank(message="Chọn chức vụ.") @Pattern(regexp="Admin|Nhân viên",message="Chỉ chọn Admin hoặc Nhân viên.") private String position;
    @Size(max=100,message="Chức vụ tối đa 100 ký tự.") private String newPosition;
    @Pattern(regexp="(?:|[A-Za-z0-9_.-]{3,50})",message="Tên đăng nhập gồm 3–50 chữ, số, dấu chấm, gạch dưới hoặc gạch ngang.")
    private String username;
    @jakarta.validation.constraints.Pattern(regexp="(?:|"+PasswordPolicy.REGEX+")",message=PasswordPolicy.MESSAGE)
    @Size(max=72,message=PasswordPolicy.MESSAGE) @lombok.ToString.Exclude private String password;
    @Pattern(regexp="(?:|[0-9]{12})",message="Số căn cước phải gồm đúng 12 chữ số.")
    @lombok.ToString.Exclude private String soCccd;
    @org.springframework.format.annotation.DateTimeFormat(iso=org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
    @PastOrPresent(message="Ngày sinh không được ở tương lai.") private java.time.LocalDate ngaySinh;
    @Pattern(regexp="(?:|Nam|Nữ|Khác)",message="Chọn giới tính hợp lệ.") private String gioiTinh;
}
