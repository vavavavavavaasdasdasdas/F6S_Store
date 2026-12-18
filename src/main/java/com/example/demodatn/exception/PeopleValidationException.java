package com.example.demodatn.exception;

// Lớp xử lý chức năng: PeopleValidationException
public class PeopleValidationException extends RuntimeException {
    private final String field;
    public PeopleValidationException(String field,String message) { super(message); this.field=field; }
    // Lấy dữ liệu field
    public String getField() { return field; }
}
