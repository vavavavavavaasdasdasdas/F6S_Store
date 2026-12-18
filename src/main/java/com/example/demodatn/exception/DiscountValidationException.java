package com.example.demodatn.exception;
// Lớp xử lý chức năng: DiscountValidationException
public class DiscountValidationException extends IllegalArgumentException {
    private final String field;
    public DiscountValidationException(String field,String message) { super(message);this.field=field; }
    // Lấy dữ liệu field
    public String getField() { return field; }
}
