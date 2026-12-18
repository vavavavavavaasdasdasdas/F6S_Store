package com.example.demodatn.repository.donhang;
import com.example.demodatn.entity.donhang.Invoice;
// Repository truy vấn cơ sở dữ liệu cho InvoiceRepository
public interface InvoiceRepository extends org.springframework.data.jpa.repository.JpaRepository<Invoice,Integer>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Invoice> {
    java.util.Optional<Invoice> findByOrder_Id(Integer id);
    boolean existsByInvoiceCode(String invoiceCode);
    @org.springframework.data.jpa.repository.Query("select i.order.id,i.id from Invoice i where i.order.id in :ids")
    java.util.List<Object[]> orderInvoiceIds(@org.springframework.data.repository.query.Param("ids") java.util.Collection<Integer> ids);
}
