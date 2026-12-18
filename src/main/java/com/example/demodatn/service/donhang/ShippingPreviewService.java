package com.example.demodatn.service.donhang;
import com.example.demodatn.dto.donhang.*;
import com.example.demodatn.entity.khachhang.Customer;
import com.example.demodatn.service.khuyenmai.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.List;
// Service xử lý logic nghiệp vụ cho ShippingPreviewService
@Service @RequiredArgsConstructor
public class ShippingPreviewService {
    private final PricingService prices;private final VoucherService vouchers;private final ShippingFeeService shipping;
    public record Preview(boolean valid,String message,BigDecimal discountAmount,BigDecimal subtotal,BigDecimal shippingFee,BigDecimal total,ShippingFeeService.Quote shipping) {}
    // Xử lý chức năng preview
    public Preview preview(List<CartItemDto> cart,DeliveryAddressForm address,Customer customer,String code,boolean geocode,String client){
        var subtotal=prices.refreshCart(cart);
        BigDecimal discount=BigDecimal.ZERO;boolean valid=true;String message="";
        if(code!=null && !code.isBlank()){var result=vouchers.validateAndCalculate(code,customer,subtotal);valid=result.valid;message=result.message;if(valid)discount=result.discountAmount;}
        BigDecimal netOrderValue=subtotal.subtract(discount).max(BigDecimal.ZERO);
        var quote=shipping.quote(address,ShippingFeeService.quantity(cart),netOrderValue,geocode,client);
        return new Preview(valid,message,discount,subtotal,quote.shippingFee(),netOrderValue.add(quote.shippingFee()),quote);
    }
}
