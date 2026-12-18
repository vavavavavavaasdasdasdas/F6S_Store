package com.example.demodatn.controller.user;
import com.example.demodatn.dto.donhang.CartItemDto;
import com.example.demodatn.dto.donhang.CheckoutRequest;
import com.example.demodatn.entity.donhang.Order;
import com.example.demodatn.entity.khachhang.Customer;
import com.example.demodatn.repository.donhang.OrderRepository;
import com.example.demodatn.repository.khachhang.CustomerRepository;
import com.example.demodatn.service.donhang.OrderService;
import com.example.demodatn.service.donhang.OrderStatusService;
import com.example.demodatn.service.donhang.PricingService;
import com.example.demodatn.service.khuyenmai.VoucherService;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Controller xử lý yêu cầu web cho OrderController
@Controller
public class OrderController {

    @InitBinder("checkoutRequest")
    void checkoutFields(org.springframework.web.bind.WebDataBinder binder) {
        // An unused optional hidden field represents no coordinate source, not an empty enum value.
        binder.registerCustomEditor(String.class,"coordinateSource",new org.springframework.beans.propertyeditors.StringTrimmerEditor(true));
    }

    private final OrderService orderService;
    private final CustomerRepository customerRepository;
    private final VoucherService voucherService;
    private final OrderRepository orderRepository;
    private final PricingService pricingService;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.CheckoutService checkout;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.VnPayService vnPayService;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.VietQrService qr;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.khachhang.ShippingAddressService shippingAddresses;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demodatn.repository.sanpham.ProductVariantRepository productVariants;

    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.ShippingFeeService shipping;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.ShippingPreviewService shippingPreview;
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.service.donhang.PosStockReservationService stockReservations;

    @Value("${shop.bank.name:}")
    private String bankName;
    @Value("${shop.bank.account:}")
    private String bankAccount;
    @Value("${shop.bank.account-name:}")
    private String bankOwner;

    public OrderController(OrderService orderService, CustomerRepository customerRepository, VoucherService voucherService, OrderRepository orderRepository, PricingService pricingService) {
        this.orderService = orderService;
        this.customerRepository = customerRepository;
        this.voucherService = voucherService;
        this.orderRepository = orderRepository;
        this.pricingService=pricingService;
    }

    // Lấy dữ liệu customer
    private Customer getCustomer(Principal principal) {
        if (principal == null) return null;
        return customerRepository.findByUser_Username(principal.getName()).orElse(null);
    }

    // Xử lý thanh toán page (URL: /checkout)
    @GetMapping("/checkout")
    public String checkoutPage(Model model, HttpSession session, Principal principal, RedirectAttributes redirectAttributes) {
        List<CartItemDto> cart = (List<CartItemDto>) session.getAttribute("cart");
        if (cart == null || cart.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Giỏ hàng rỗng.");
            return "redirect:/cart";
        }
        
        BigDecimal subTotal;
        try {
            subTotal=pricingService.refreshCart(cart);
            if (stockReservations != null) {
                for (CartItemDto item : cart) {
                    var pv = productVariants.findById(item.getVariantId()).orElse(null);
                    int avail = stockReservations.availableOnline(pv);
                    if (pv == null || item.getQuantity() > avail) {
                        model.addAttribute("cartWarning", "Sản phẩm " + item.getProductName() + " (Size " + item.getSize() + ") chỉ còn " + avail + " sản phẩm khả dụng.");
                        break;
                    }
                }
            }
        }
        catch(IllegalArgumentException ex) {
            model.addAttribute("cartWarning",ex.getMessage());
            subTotal=cart.stream().map(CartItemDto::getTotalPrice).reduce(BigDecimal.ZERO,BigDecimal::add);
        }


        
        Customer customer = getCustomer(principal);
        var addressBook=customer==null ? java.util.List.<com.example.demodatn.entity.khachhang.ShippingAddress>of() : shippingAddresses.list(principal.getName());
        model.addAttribute("shippingAddresses",addressBook);
        if (!model.containsAttribute("checkoutRequest")) {
            CheckoutRequest req = new CheckoutRequest();
            if (customer != null) {
                req.setReceiverName(customer.getFullName());
                req.setPhone(customer.getPhone());
                req.setEmail(customer.getEmail());
                req.setShippingAddress(customer.getAddress());req.setStreetAddress(customer.getAddress());
                addressBook.stream().filter(com.example.demodatn.entity.khachhang.ShippingAddress::isDefaultAddress).findFirst().ifPresent(a -> {
                    req.setShippingAddressId(a.getId());req.setReceiverName(a.getReceiverName());req.setPhone(a.getPhone());req.setShippingAddress(a.getAddress());req.setWardId(a.getWard()==null?null:a.getWard().getId());req.setStreetAddress(a.getDisplayStreetAddress());req.setLatitude(a.getLatitude());req.setLongitude(a.getLongitude());req.setCoordinateSource(a.getCoordinateSource());req.setProvinceId(a.getProvince()==null?null:a.getProvince().getId());
                });
            }
            model.addAttribute("checkoutRequest", req);
        }
        
        model.addAttribute("cartItems", cart);
        Map<Integer,String> variantImages=new HashMap<>();
        Map<Integer,String> variantCodes=new HashMap<>();
        for (CartItemDto item:cart) productVariants.findById(item.getVariantId()).ifPresent(v->{
            variantImages.put(v.getId(),v.getProduct().getDisplayImageUrl());
            variantCodes.put(v.getId(),v.getProduct().getCode());
        });
        model.addAttribute("variantImages",variantImages);
        model.addAttribute("variantCodes",variantCodes);
        model.addAttribute("variantPrices",cart.stream().collect(java.util.stream.Collectors.toMap(CartItemDto::getVariantId,i->pricingService.priceForVariant(i.getVariantId()),(a,b)->a)));
        model.addAttribute("subTotal", subTotal);
        model.addAttribute("itemCount",cart.stream().mapToInt(CartItemDto::getQuantity).sum());
        var form=(CheckoutRequest)model.getAttribute("checkoutRequest");
        com.example.demodatn.service.donhang.ShippingFeeService.Quote quote;
        try{quote=shipping.quote(form,com.example.demodatn.service.donhang.ShippingFeeService.quantity(cart),subTotal,false,"checkout");}
        catch(IllegalArgumentException ex){model.addAttribute("error",ex.getMessage());quote=shipping.quote(new com.example.demodatn.dto.donhang.DeliveryAddressForm(),com.example.demodatn.service.donhang.ShippingFeeService.quantity(cart),subTotal,false,"checkout");}
        var checkoutVouchers = voucherService.checkoutOptions(customer, subTotal);
        VoucherService.CheckoutVoucher recommendedVoucher = null;
        if (form != null && (form.getVoucherCode() == null || form.getVoucherCode().isBlank())) {
            recommendedVoucher = checkoutVouchers.stream().filter(v -> v.eligible() && v.best()).findFirst()
                    .or(() -> checkoutVouchers.stream().filter(VoucherService.CheckoutVoucher::eligible).findFirst())
                    .orElse(null);
            if (recommendedVoucher != null) {
                form.setVoucherCode(recommendedVoucher.code());
            }
        } else if (form != null && form.getVoucherCode() != null) {
            String activeCode = form.getVoucherCode().trim();
            recommendedVoucher = checkoutVouchers.stream()
                    .filter(v -> v.eligible() && v.code().equalsIgnoreCase(activeCode))
                    .findFirst().orElse(null);
        }
        BigDecimal initialDiscount = recommendedVoucher != null ? recommendedVoucher.discountAmount() : BigDecimal.ZERO;
        model.addAttribute("shippingQuote", quote);
        model.addAttribute("shippingFee", quote.shippingFee());
        model.addAttribute("selectedVoucher", recommendedVoucher);
        model.addAttribute("initialDiscount", initialDiscount);
        model.addAttribute("total", subTotal.subtract(initialDiscount).max(BigDecimal.ZERO).add(quote.shippingFee()));
        model.addAttribute("checkoutVouchers", checkoutVouchers);
        
        model.addAttribute("bankName", bankName);
        model.addAttribute("bankAccount", bankAccount);
        model.addAttribute("bankOwner", bankOwner);

        return "user/thanh-toan";
    }

    // Xử lý thanh toán vouchers (URL: /checkout/vouchers)
    @GetMapping("/checkout/vouchers")
    @ResponseBody
    public ResponseEntity<?> checkoutVouchers(HttpSession session, Principal principal) {
        @SuppressWarnings("unchecked") var cart=(List<CartItemDto>)session.getAttribute("cart");
        if(cart==null || cart.isEmpty())return ResponseEntity.badRequest().body(Map.of("message","Giỏ hàng rỗng."));
        try { return ResponseEntity.ok(voucherService.checkoutOptions(getCustomer(principal),pricingService.refreshCart(cart))); }
        catch(IllegalArgumentException ex){return ResponseEntity.badRequest().body(Map.of("message",ex.getMessage()));}
    }

    // Xử lý thanh toán preview (URL: /checkout/preview)
    @PostMapping("/checkout/preview")
    @ResponseBody
    public ResponseEntity<?> checkoutPreview(@ModelAttribute CheckoutRequest request, BindingResult errors,
                                              HttpSession session, Principal principal) {
        @SuppressWarnings("unchecked") var cart=(List<CartItemDto>)session.getAttribute("cart");
        if(cart==null || cart.isEmpty())return ResponseEntity.badRequest().body(Map.of("message","Giỏ hàng rỗng."));
        if(errors.hasErrors())return ResponseEntity.badRequest().body(Map.of("message","Thông tin giao hàng không hợp lệ."));
        try {
            var preview=shippingPreview.preview(cart,request,getCustomer(principal),request.getVoucherCode(),false,"checkout");
            // The order code is assigned only when placed. This reference is a preview, never a payment confirmation.
            return ResponseEntity.ok(Map.of("pricing",preview,"qr",qr.create(preview.total(),"F6SCHECKOUT")));
        } catch(IllegalArgumentException ex){return ResponseEntity.badRequest().body(Map.of("message",ex.getMessage()));}
    }
    
    // Kiểm tra hợp lệ dữ liệu voucher (URL: /checkout/validate-voucher-ajax)
    @PostMapping("/checkout/validate-voucher-ajax")
    @ResponseBody
    public ResponseEntity<?> validateVoucher(@RequestParam String code,@ModelAttribute com.example.demodatn.dto.donhang.DeliveryAddressForm address,org.springframework.validation.BindingResult errors,HttpSession session,Principal principal) {
        @SuppressWarnings("unchecked") var cart=(List<CartItemDto>)session.getAttribute("cart");
        if(cart==null || cart.isEmpty())return ResponseEntity.badRequest().body(Map.of("message","Giỏ hàng rỗng."));
        if(errors.hasErrors())return ResponseEntity.badRequest().body(Map.of("message","Thông tin giao hàng không hợp lệ."));
        try{return ResponseEntity.ok(shippingPreview.preview(cart,address,getCustomer(principal),code,false,"voucher"));}
        catch(IllegalArgumentException ex){return ResponseEntity.badRequest().body(Map.of("message",ex.getMessage()));}
    }

    // Xử lý chức năng order (URL: /checkout/place)
    @PostMapping("/checkout/place")
    public String placeOrder(@Valid @ModelAttribute("checkoutRequest") CheckoutRequest request, BindingResult result, 
                           HttpSession session, Principal principal, RedirectAttributes redirectAttributes, Model model,
                           jakarta.servlet.http.HttpServletRequest servletRequest) {
        
        List<CartItemDto> cart = (List<CartItemDto>) session.getAttribute("cart");
        if (cart == null || cart.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Giỏ hàng rỗng.");
            return "redirect:/cart";
        }
        
        BigDecimal subTotal;
        try {
            subTotal=pricingService.refreshCart(cart);
            if (stockReservations != null) {
                for (CartItemDto item : cart) {
                    var pv = productVariants.findById(item.getVariantId()).orElse(null);
                    int avail = stockReservations.availableOnline(pv);
                    if (pv == null || item.getQuantity() > avail) {
                        throw new IllegalArgumentException("Sản phẩm " + item.getProductName() + " (Size " + item.getSize() + ") chỉ còn " + avail + " sản phẩm khả dụng.");
                    }
                }
            }
        }
        catch(IllegalArgumentException ex) { redirectAttributes.addFlashAttribute("error",ex.getMessage());return "redirect:/cart"; }

        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.checkoutRequest", result);
            redirectAttributes.addFlashAttribute("checkoutRequest", request);
            return "redirect:/checkout";
        }

        Customer customer = getCustomer(principal);
        try {
            if(request.getShippingAddressId()!=null) {
                if (principal == null) throw new IllegalArgumentException("Địa chỉ nhận hàng không hợp lệ.");
                shippingAddresses.owned(principal.getName(),request.getShippingAddressId());
            }
            shipping.prepare(request, principal != null ? principal.getName() : "guest");
            Order order = checkout.place(request, cart, customer, principal != null ? principal.getName() : null);
            session.removeAttribute("cart");
            session.setAttribute("guestOrderId", order.getId());

            if ("VNPAY".equalsIgnoreCase(request.getPaymentMethod())) {
                String forwarded = servletRequest.getHeader("X-Forwarded-For");
                String ip = (forwarded != null && !forwarded.isBlank()) ? forwarded.split(",")[0].trim() : servletRequest.getRemoteAddr();
                String paymentUrl = vnPayService.createPaymentUrl(order, ip);
                return "redirect:" + paymentUrl;
            }

            return "redirect:/orders/success/" + order.getId();
        } catch (IllegalArgumentException | com.example.demodatn.exception.PeopleValidationException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            redirectAttributes.addFlashAttribute("checkoutRequest", request);
            return "redirect:/checkout";
        }
    }

    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.util.Pagination pagination;

    // Xử lý chức năng history (URL: /orders)
    @GetMapping("/orders")
    public String history(Principal principal,
                          @RequestParam(defaultValue="") String q,
                          @RequestParam(required=false) String status,
                          @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required=false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          @RequestParam(defaultValue="0") String page,
                          Model model) {
        Customer customer = getCustomer(principal);
        String kw = q == null ? "" : q.trim();
        String st = (status != null && !status.isBlank()) ? status.trim() : null;
        org.springframework.data.domain.Page<Order> result;
        if (customer == null) {
            result = new PageImpl<>(List.of(), pagination.request(page, 0, Sort.unsorted()), 0);
        } else {
            Specification<Order> spec = (root, cq, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                predicates.add(cb.equal(root.get("customer").get("id"), customer.getId()));
                predicates.add(cb.equal(root.get("orderType"), "ONLINE"));
                if (!kw.isEmpty()) {
                    String code = kw.toUpperCase(Locale.ROOT);
                    predicates.add(cb.like(cb.upper(root.get("orderCode")),
                            "%" + code.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%", '!'));
                }
                if (st != null) {
                    predicates.add(cb.equal(root.get("status"), st));
                }
                if (from != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()));
                }
                if (to != null) {
                    predicates.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay()));
                }
                return cb.and(predicates.toArray(new Predicate[0]));
            };
            result = pagination.load(page, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")),
                    request -> orderRepository.findAll(spec, request));
        }
        model.addAttribute("statusLabels",OrderStatusService.LABELS);
        model.addAttribute("orders",result.getContent());
        model.addAttribute("orderPage",result);
        model.addAttribute("q",q);
        model.addAttribute("status",st);
        model.addAttribute("from",from);
        model.addAttribute("to",to);
        int activeFilterCount = 0;
        if (!kw.isEmpty()) activeFilterCount++;
        if (st != null) activeFilterCount++;
        if (from != null) activeFilterCount++;
        if (to != null) activeFilterCount++;
        model.addAttribute("activeFilterCount", activeFilterCount);
        return "user/don-hang";
    }

    @org.springframework.beans.factory.annotation.Autowired private OrderStatusService statuses;

    // Hủy cancel (URL: /orders/{id}/cancel)
    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable Integer id,Principal principal,RedirectAttributes flash) {
        try { statuses.cancelByCustomer(id,principal.getName()); flash.addFlashAttribute("message","Đã hủy đơn hàng. Hàng đã trừ được hoàn kho một lần."); }
        catch(IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/orders/"+id;
    }

    // Xử lý chức năng invoice (URL: /orders/{id}/hoa-don)
    @org.springframework.beans.factory.annotation.Autowired private com.example.demodatn.repository.donhang.InvoiceRepository invoices;
    @GetMapping("/orders/{id}/hoa-don")
    public String invoice(@PathVariable Integer id,Principal principal,Model model) {
        Order order=customerOrder(id,principal);
        var invoice=invoices.findByOrder_Id(id).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        model.addAttribute("order",order);model.addAttribute("invoice",invoice);return "user/hoa-don";
    }

    // Xem chi tiết detail (URL: /orders/{id})
    @GetMapping("/orders/{id}")
    public String detail(@PathVariable Integer id, Principal principal, Model model) {
        Order order = customerOrder(id,principal);
        model.addAttribute("order",order);model.addAttribute("orderDetails",order.getOrderDetails());
        model.addAttribute("statusLabels",OrderStatusService.LABELS);
        model.addAttribute("canCancel",statuses.canCustomerCancel(order));
        model.addAttribute("invoice",invoices.findByOrder_Id(id).orElse(null));
        return "user/chi-tiet-don-hang";
    }

    // Xử lý chức năng order
    private Order customerOrder(Integer id, Principal principal) {
        Order order = orderRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        Customer customer = getCustomer(principal);
        if(customer==null || order.getCustomer()==null || !customer.getId().equals(order.getCustomer().getId()))
            throw new org.springframework.security.access.AccessDeniedException("Không có quyền truy cập");
        return order;
    }

    // Xử lý chức năng success (URL: /orders/success/{id})
    @GetMapping("/orders/success/{id}")
    public String orderSuccess(@PathVariable Integer id, Principal principal, HttpSession session, Model model) {
        Order order;
        if (principal != null) {
            order = customerOrder(id, principal);
        } else {
            order = orderRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
            Integer guestOrderId = (Integer) session.getAttribute("guestOrderId");
            if (order.getCustomer() != null && (guestOrderId == null || !guestOrderId.equals(id))) {
                throw new org.springframework.security.access.AccessDeniedException("Không có quyền truy cập");
            }
        }

        model.addAttribute("order", order);
        model.addAttribute("bankName", bankName);
        model.addAttribute("bankAccount", bankAccount);
        model.addAttribute("bankOwner", bankOwner);
        return "user/dat-hang-thanh-cong";
    }
}
