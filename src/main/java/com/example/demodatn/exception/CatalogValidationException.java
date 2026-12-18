package com.example.demodatn.exception;
// Lớp xử lý chức năng: CatalogValidationException
public class CatalogValidationException extends RuntimeException {
    private final String field;
    public CatalogValidationException(String field, String message) { super(message); this.field = field; }
    // Lấy dữ liệu field
    public String getField() { return field; }
}

