package com.example.demodatn.service.sanpham;
import com.example.demodatn.dto.sanpham.AdminProductForm;
import com.example.demodatn.dto.sanpham.LookupForm;
import com.example.demodatn.dto.sanpham.VariantForm;
import com.example.demodatn.entity.sanpham.Category;
import com.example.demodatn.entity.sanpham.Material;
import com.example.demodatn.entity.sanpham.Product;
import com.example.demodatn.entity.sanpham.ProductVariant;
import com.example.demodatn.entity.sanpham.Size;
import com.example.demodatn.entity.sanpham.Sole;
import com.example.demodatn.exception.CatalogValidationException;
import com.example.demodatn.repository.donhang.OrderDetailRepository;
import com.example.demodatn.repository.khuyenmai.PromotionDetailRepository;
import com.example.demodatn.repository.sanpham.CategoryRepository;
import com.example.demodatn.repository.sanpham.InventoryLogRepository;
import com.example.demodatn.repository.sanpham.MaterialRepository;
import com.example.demodatn.repository.sanpham.ProductRepository;
import com.example.demodatn.repository.sanpham.ProductVariantRepository;
import com.example.demodatn.repository.sanpham.SizeRepository;
import com.example.demodatn.util.VietnameseText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

// Service xử lý logic nghiệp vụ cho AdminCatalogService
@Service @RequiredArgsConstructor
public class AdminCatalogService {
    private final ProductRepository products;
    private final com.example.demodatn.repository.sanpham.ProductCodeRepository codes;
    private final ProductVariantRepository variants;
    private final CategoryRepository categories;
    private final SizeRepository sizes;
    private final MaterialRepository materials;
    private final com.example.demodatn.repository.sanpham.ColorRepository colors;
    private final com.example.demodatn.repository.sanpham.SoleRepository soles;
    private final OrderDetailRepository details;
    private final com.example.demodatn.repository.donhang.PosHeldItemRepository heldItems;
    private final PromotionDetailRepository promotions;
    private final InventoryLogRepository inventoryLogs;
    private final InventoryService inventory;
    private final ProductImageStorage images;
    private final ProductGalleryService gallery;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demodatn.service.donhang.PosStockReservationService stockReservations;

    // Xử lý chức năng admin for creation
    private void requireAdminForCreation() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Chỉ quản trị viên mới được tạo mới danh mục.");
        }
    }

    // Tạo mới lookup
    private <T> T createLookup(java.util.function.Supplier<T> save,String field) {
        try { return save.get(); }
        catch(org.springframework.dao.DataIntegrityViolationException ex) {
            throw new CatalogValidationException(field,"Giá trị vừa được tạo hoặc đã tồn tại. Chọn lại trong danh sách rồi lưu.");
        }
    }

    // Xử lý chức năng or create category
    @Transactional
    public Category resolveOrCreateCategory(String raw, String field) {
        requireAdminForCreation();
        String name = VietnameseText.clean(raw);
        if (name.isEmpty() || name.length() > 100)
            throw new CatalogValidationException(field, "Tên thương hiệu từ 1 đến 100 ký tự.");
        for (Category existing : categories.findAll()) {
            if (VietnameseText.sameFolded(existing.getName(), name)) {
                if (!Boolean.TRUE.equals(existing.getStatus()))
                    throw new CatalogValidationException(field, "Thương hiệu đã tồn tại nhưng đang ẩn.");
                return existing;
            }
        }
        Category created = new Category();
        created.setName(name);
        created.setStatus(true);
        return createLookup(()->categories.saveAndFlush(created),field);
    }

    // Xử lý chức năng or create sole
    @Transactional
    public Sole resolveOrCreateSole(String raw, String field) {
        requireAdminForCreation();
        String name = VietnameseText.clean(raw);
        if (name.isEmpty() || name.length() > 100)
            throw new CatalogValidationException(field, "Tên đế giày từ 1 đến 100 ký tự.");
        for (Sole existing : soles.findAll()) {
            if (VietnameseText.sameFolded(existing.getName(), name)) {
                if (!Boolean.TRUE.equals(existing.getStatus()))
                    throw new CatalogValidationException(field, "Đế giày đã tồn tại nhưng đang ẩn.");
                return existing;
            }
        }
        Sole created = new Sole();
        created.setName(name);
        created.setStatus(true);
        return createLookup(()->soles.saveAndFlush(created),field);
    }

    // Xử lý chức năng or create material
    @Transactional
    public Material resolveOrCreateMaterial(String raw, String field) {
        requireAdminForCreation();
        String name = VietnameseText.clean(raw);
        if (name.isEmpty() || name.length() > 100)
            throw new CatalogValidationException(field, "Tên chất liệu từ 1 đến 100 ký tự.");
        for (Material existing : materials.findAll()) {
            if (VietnameseText.sameFolded(existing.getName(), name)) {
                if (!Boolean.TRUE.equals(existing.getStatus()))
                    throw new CatalogValidationException(field, "Chất liệu đã tồn tại nhưng đang ẩn.");
                return existing;
            }
        }
        Material created = new Material();
        created.setName(name);
        created.setStatus(true);
        return createLookup(()->materials.saveAndFlush(created),field);
    }

    // Xử lý chức năng or create size
    @Transactional
    public Size resolveOrCreateSize(String raw, String field) {
        requireAdminForCreation();
        String value = VietnameseText.clean(raw);
        if (value.isEmpty() || value.length() > 10)
            throw new CatalogValidationException(field, "Kích cỡ từ 1 đến 10 ký tự.");
        for (Size existing : sizes.findAll()) {
            if (VietnameseText.sameFolded(existing.getSizeValue(), value)) {
                return existing;
            }
        }
        Size created = new Size();
        created.setSizeValue(value);
        return createLookup(()->sizes.saveAndFlush(created),field);
    }

    // Xử lý chức năng or create color
    @Transactional
    public com.example.demodatn.entity.sanpham.Color resolveOrCreateColor(String raw,String field) {
        requireAdminForCreation();
        String name=VietnameseText.clean(raw);
        if(name.isEmpty() || name.length()>100)throw new CatalogValidationException(field,"Tên màu sắc từ 1 đến 100 ký tự.");
        for(var color:colors.findAll()) if(VietnameseText.sameFolded(color.getName(),name)) {
            if(!Boolean.TRUE.equals(color.getStatus()))throw new CatalogValidationException(field,"Màu sắc đã tồn tại nhưng đang ẩn.");
            return color;
        }
        var color=new com.example.demodatn.entity.sanpham.Color();color.setName(name);return createLookup(()->colors.saveAndFlush(color),field);
    }

    // Xử lý chức năng product
    public Product product(Integer id) {
        return products.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy sản phẩm."));
    }
    // Xử lý chức năng variant
    public ProductVariant variant(Integer id) {
        return variants.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy biến thể."));
    }
    // Lưu thông tin product
    @Transactional
    public Product saveProduct(AdminProductForm form) {
        if (form.getNewCategoryName() != null && !form.getNewCategoryName().isBlank()) {
            form.setCategoryId(resolveOrCreateCategory(form.getNewCategoryName(), "categoryId").getId());
        }
        if(form.getNewInitialColorName()!=null && !form.getNewInitialColorName().isBlank())
            form.setInitialColorId(resolveOrCreateColor(form.getNewInitialColorName(),"initialColorId").getId());
        if((form.getNewInitialSoleName()!=null && !form.getNewInitialSoleName().isBlank())
                || (form.getNewSoleName()!=null && !form.getNewSoleName().isBlank()))
            throw new CatalogValidationException("initialSoleId","Không cho phép gõ tạo mới đế giày trên biểu mẫu sản phẩm. Chỉ chọn từ danh sách đang hoạt động.");
        if (form.getNewInitialMaterialName() != null && !form.getNewInitialMaterialName().isBlank()) {
            throw new CatalogValidationException("initialMaterialId", "Không cho phép gõ tạo mới chất liệu trên biểu mẫu sản phẩm. Chỉ chọn từ danh sách đang hoạt động.");
        }
        if (form.getId() == null && form.getInitialMaterialId() != null) {
            materials.findById(form.getInitialMaterialId()).filter(m -> Boolean.TRUE.equals(m.getStatus()))
                    .orElseThrow(() -> new CatalogValidationException("initialMaterialId", "Chọn chất liệu đang hiển thị."));
        }
        if (form.getId() == null && form.getInitialSoleId() != null) {
            soles.findById(form.getInitialSoleId()).filter(s -> Boolean.TRUE.equals(s.getStatus()))
                    .orElseThrow(() -> new CatalogValidationException("initialSoleId", "Chọn đế giày đang hiển thị."));
        }
        if (form.getNewInitialSizeValue() != null && !form.getNewInitialSizeValue().isBlank()) {
            Size newSize = resolveOrCreateSize(form.getNewInitialSizeValue(), "initialSizeIds");
            var sizeIds = new java.util.ArrayList<>(form.getInitialSizeIds() == null ? java.util.List.of() : form.getInitialSizeIds());
            sizeIds.removeIf(id -> id != null && id <= 0);
            if(sizeIds.contains(newSize.getId()))throw new CatalogValidationException("initialSizeIds","Kích cỡ đã được chọn. Không tạo biến thể trùng.");
            sizeIds.add(newSize.getId());
            form.setInitialSizeIds(sizeIds);
        }
        boolean initialize = form.getId() == null && form.getInitialSizeIds() != null && !form.getInitialSizeIds().isEmpty();
        Material initialMaterial = null;
        com.example.demodatn.entity.sanpham.Color initialColor = null;
        Sole initialSole = null;
        java.util.List<Size> initialSizes = new java.util.ArrayList<>();
        if (initialize) {
            initialColor = colors.findById(form.getInitialColorId()==null?-1:form.getInitialColorId()).filter(c->Boolean.TRUE.equals(c.getStatus()))
                .orElseThrow(()->new CatalogValidationException("initialColorId","Chọn màu sắc đang hiển thị."));
            initialSole = soles.findById(form.getInitialSoleId()==null?-1:form.getInitialSoleId()).filter(c->Boolean.TRUE.equals(c.getStatus()))
                .orElseThrow(()->new CatalogValidationException("initialSoleId","Chọn đế giày đang hiển thị."));
            if (form.getInitialMaterialId() == null)
                throw new CatalogValidationException("initialMaterialId","Chọn chất liệu khi chọn kích cỡ ban đầu.");
            initialMaterial = materials.findById(form.getInitialMaterialId()).filter(m -> Boolean.TRUE.equals(m.getStatus()))
                    .orElseThrow(() -> new CatalogValidationException("initialMaterialId","Chọn chất liệu đang hiển thị."));
            if (form.getInitialPrice() == null || form.getInitialPrice().signum() <= 0 || form.getInitialPrice().stripTrailingZeros().scale() > 0
                    || form.getInitialPrice().precision() - form.getInitialPrice().scale() > 16)
                throw new CatalogValidationException("initialPrice","Nhập giá nguyên đồng lớn hơn 0, tối đa 16 chữ số.");
            if (form.getInitialQuantity() == null || form.getInitialQuantity() < 0)
                throw new CatalogValidationException("initialQuantity","Nhập tồn kho ban đầu từ 0 trở lên.");
            if(new java.util.HashSet<>(form.getInitialSizeIds()).size()!=form.getInitialSizeIds().size())throw new CatalogValidationException("initialSizeIds","Kích cỡ đã được chọn. Không tạo biến thể trùng.");
            for (Integer sizeId : form.getInitialSizeIds()) {
                if (sizeId == null) throw new CatalogValidationException("initialSizeIds","Kích cỡ không hợp lệ.");
                initialSizes.add(sizes.findById(sizeId).orElseThrow(() -> new CatalogValidationException("initialSizeIds","Kích cỡ không tồn tại.")));
            }
        }
        if (form.getCategoryId() == null)
            throw new CatalogValidationException("categoryId","Chọn thương hiệu.");
        Category category = categories.findById(form.getCategoryId()).orElseThrow(() -> new CatalogValidationException("categoryId","Thương hiệu không tồn tại."));
        Product product = form.getId() == null ? new Product() : products.lockById(form.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(form.getId()==null) product.setCode(codes.next());
        form.setCode(product.getCode());
        product.setName(form.getName().trim()); product.setDescription(form.getDescription());
        product.setCategory(category); product.setStatus(form.getStatus());
        products.saveAndFlush(product);
        gallery.save(product,form);
        if (initialize) {
            for (Size size : initialSizes) {
                var variantForm=new VariantForm();variantForm.setProductId(product.getId());variantForm.setSizeId(size.getId());
                variantForm.setMaterialId(initialMaterial.getId());variantForm.setColorId(initialColor.getId());variantForm.setSoleId(initialSole.getId());
                variantForm.setPrice(form.getInitialPrice());variantForm.setQuantity(form.getInitialQuantity());variantForm.setStatus(true);
                try {saveVariant(variantForm);}
                catch(CatalogValidationException ex) {
                    String field=switch(ex.getField()) {case "price"->"initialPrice";case "quantity"->"initialQuantity";case "sizeId"->"initialSizeIds";case "colorId"->"initialColorId";case "soleId"->"initialSoleId";default->"initialMaterialId";};
                    throw new CatalogValidationException(field,ex.getMessage());
                }
            }
        }
        return products.saveAndFlush(product);
    }
    // Xử lý chức năng status
    @Transactional
    public void productStatus(Integer id,boolean selling) {
        Product product=products.lockById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        product.setStatus(selling);
    }
    // Xử lý chức năng status
    @Transactional
    public Integer variantStatus(Integer id,boolean selling) {
        ProductVariant variant=variants.findForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        variant.setStatus(selling);return variant.getProduct().getId();
    }
    // Xóa product
    @Transactional
    public String deleteProduct(Integer id) {
        Product product = product(id);
        if (details.existsByProductVariant_Product_Id(id)) {
            product.setStatus(false);
            return "Sản phẩm đã có trong đơn hàng: đã chuyển sang ngừng bán, không xóa dữ liệu đơn cũ. Hãy dùng nút Ngừng bán để quản lý trạng thái.";
        }
        if (variants.existsByProduct_Id(id) || inventoryLogs.existsByVariant_Product_Id(id) || !promotions.findByProductId(id).isEmpty()) {
            product.setStatus(false);
            return "Sản phẩm có biến thể/lịch sử liên quan: đã chuyển sang ngừng bán để bảo toàn tồn kho và lịch sử.";
        }
        gallery.removeForProduct(id);
        products.delete(product);
        products.flush();
        return "Đã xóa sản phẩm chưa có dữ liệu liên quan.";
    }
    // Lưu thông tin variant
    @Transactional
    public ProductVariant saveVariant(VariantForm form) {
        if(form.getPrice()==null || form.getPrice().signum()<=0 || form.getPrice().stripTrailingZeros().scale()>0 || form.getPrice().compareTo(new java.math.BigDecimal("9999999999999999"))>0)
            throw new CatalogValidationException("price","Giá phải là số nguyên đồng lớn hơn 0, tối đa 16 chữ số.");
        if(form.getQuantity()==null || form.getQuantity()<0)throw new CatalogValidationException("quantity","Tồn kho không được âm.");
        if(form.getStatus()==null)throw new CatalogValidationException("status","Chọn trạng thái.");
        if (form.getNewSizeValue() != null && !form.getNewSizeValue().isBlank()) {
            form.setSizeId(resolveOrCreateSize(form.getNewSizeValue(), "sizeId").getId());
        }
        if (form.getNewMaterialName() != null && !form.getNewMaterialName().isBlank()) {
            form.setMaterialId(resolveOrCreateMaterial(form.getNewMaterialName(), "materialId").getId());
        }
        if(form.getNewColorName()!=null && !form.getNewColorName().isBlank())
            form.setColorId(resolveOrCreateColor(form.getNewColorName(),"colorId").getId());
        if(form.getNewSoleName()!=null && !form.getNewSoleName().isBlank())
            form.setSoleId(resolveOrCreateSole(form.getNewSoleName(),"soleId").getId());
        if (form.getProductId() == null)
            throw new CatalogValidationException("productId", "Chọn sản phẩm.");
        Product product = products.lockById(form.getProductId()).orElseThrow(() -> new CatalogValidationException("productId", "Sản phẩm không tồn tại."));
        if (form.getSizeId() == null)
            throw new CatalogValidationException("sizeId", "Chọn kích cỡ.");
        Size size = sizes.findById(form.getSizeId()).orElseThrow(() -> new CatalogValidationException("sizeId","Kích cỡ không tồn tại."));
        ProductVariant current = form.getId() == null ? null : inventory.lock(form.getId());
        if (form.getMaterialId() == null)
            throw new CatalogValidationException("materialId", "Chọn chất liệu.");
        Material material = materials.findById(form.getMaterialId()).filter(m -> Boolean.TRUE.equals(m.getStatus())
                || (current != null && current.getMaterial().getId().equals(m.getId())))
                .orElseThrow(() -> new CatalogValidationException("materialId","Chọn chất liệu đang hiển thị."));
        var color=colors.findById(form.getColorId()==null?-1:form.getColorId()).filter(c->Boolean.TRUE.equals(c.getStatus()) || (current!=null && current.getColor().getId().equals(c.getId())))
            .orElseThrow(()->new CatalogValidationException("colorId","Chọn màu sắc đang hiển thị."));
        var sole=soles.findById(form.getSoleId()==null?-1:form.getSoleId()).filter(c->Boolean.TRUE.equals(c.getStatus()) || (current!=null && current.getSole().getId().equals(c.getId())))
            .orElseThrow(()->new CatalogValidationException("soleId","Chọn đế giày đang hiển thị."));
        var firstExisting = variants.findFirstByProduct_IdAndIdNot(product.getId(), form.getId() == null ? -1 : form.getId());
        if (firstExisting.isPresent()) {
            if (!firstExisting.get().getMaterial().getId().equals(material.getId())) {
                throw new CatalogValidationException("materialId", "Sản phẩm này có chất liệu cố định là " + firstExisting.get().getMaterial().getName() + ". Sang chất liệu khác là sản phẩm khác.");
            }
            if (!firstExisting.get().getSole().getId().equals(sole.getId())) {
                throw new CatalogValidationException("soleId", "Sản phẩm này có đế giày cố định là " + firstExisting.get().getSole().getName() + ". Sang đế giày khác là sản phẩm khác.");
            }
        }
        if (variants.existsByProduct_IdAndSize_IdAndMaterial_IdAndColor_IdAndSole_IdAndIdNot(product.getId(),size.getId(),material.getId(),color.getId(),sole.getId(),form.getId()==null ? -1 : form.getId()))
            throw new CatalogValidationException("materialId","Bộ năm sản phẩm, kích cỡ, chất liệu, màu sắc và đế giày đã tồn tại.");
        ProductVariant variant = form.getId() == null ? new ProductVariant() : current;
        if (form.getId() != null && !variant.getProduct().getId().equals(product.getId()))
            throw new CatalogValidationException("productId","Không thể chuyển biến thể sang sản phẩm khác.");
        int before = variant.getQuantity();
        if (form.getId() != null && !java.util.Objects.equals(form.getExpectedQuantity(),before))
            throw new CatalogValidationException("quantity","Tồn kho đã thay đổi, tải lại");
        if (form.getId() != null && before != form.getQuantity() && (form.getReason()==null || form.getReason().isBlank()))
            throw new CatalogValidationException("reason","Nhập lý do khi thay đổi số lượng.");
        if(form.getId()!=null && before!=form.getQuantity()) {
            var adjustment=new com.example.demodatn.dto.sanpham.InventoryForm();
            adjustment.setVariantId(variant.getId());adjustment.setMode("SET");
            adjustment.setExpectedQuantity(form.getExpectedQuantity());adjustment.setQuantity(form.getQuantity());adjustment.setReason(form.getReason());
            inventory.adjust(adjustment);
        }
        variant.setProduct(product); variant.setSize(size); variant.setMaterial(material); variant.setColor(color); variant.setSole(sole); variant.setPrice(form.getPrice()); variant.setStatus(form.getStatus());
        variants.saveAndFlush(variant);
        if(form.getId()==null) inventory.initialize(variant,form.getQuantity());
        if (stockReservations != null && variant.getId() != null) {
            stockReservations.notifyVariantsChangedAfterCommit(java.util.List.of(variant.getId()));
        }
        return variant;
    }
    // Tạo mới variants
    @Transactional
    public java.util.List<ProductVariant> createVariants(com.example.demodatn.dto.sanpham.VariantBatchForm batch) {
        Product lockedProduct = products.lockById(batch.getProductId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        var existingVar = variants.findFirstByProduct_Id(batch.getProductId());
        if (existingVar.isPresent()) {
            batch.setMaterialId(existingVar.get().getMaterial().getId());
            batch.setSoleId(existingVar.get().getSole().getId());
        } else if (lockedProduct.getSole() != null && batch.getSoleId() == null) {
            batch.setSoleId(lockedProduct.getSole().getId());
        }
        if(batch.getSizeIds()==null || batch.getSizeIds().isEmpty() || batch.getSizeIds().size()>100)
            throw new CatalogValidationException("sizeIds","Chọn từ 1 đến 100 kích cỡ.");
        if(new java.util.HashSet<>(batch.getSizeIds()).size()!=batch.getSizeIds().size())throw new CatalogValidationException("sizeIds","Kích cỡ trùng trong yêu cầu. Không tạo biến thể nào.");
        var saved=new java.util.ArrayList<ProductVariant>();
        for(Integer sizeId:new java.util.LinkedHashSet<>(batch.getSizeIds())) {
            var form=new VariantForm();form.setProductId(batch.getProductId());form.setSizeId(sizeId);
            form.setColorId(batch.getColorId());form.setNewColorName(batch.getNewColorName());
            form.setMaterialId(batch.getMaterialId());form.setNewMaterialName(batch.getNewMaterialName());
            form.setSoleId(batch.getSoleId());form.setNewSoleName(batch.getNewSoleName());
            form.setPrice(batch.getPrice());form.setQuantity(batch.getQuantity());form.setStatus(true);
            try { saved.add(saveVariant(form)); }
            catch(CatalogValidationException ex) {
                if(ex.getMessage().startsWith("Bộ năm"))throw new CatalogValidationException("sizeIds","Có tổ hợp đã tồn tại. Không tạo biến thể nào; bỏ kích cỡ trùng rồi thử lại.");
                throw ex;
            }
        }
        return saved;
    }
    // Kiểm tra quyền/điều kiện delete variant
    public boolean canDeleteVariant(Integer id) {return !details.existsByProductVariant_Id(id) && !heldItems.existsByVariant_Id(id);}
    // Xóa variant
    @Transactional
    public void deleteVariant(Integer productId,Integer id) {
        ProductVariant variant=inventory.lock(id);
        if(!variant.getProduct().getId().equals(productId))throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if(details.existsByProductVariant_Id(id) || heldItems.existsByVariant_Id(id))
            throw new CatalogValidationException("id","Biến thể đã có trong đơn hoặc hóa đơn chờ. Hãy dùng Ngừng bán.");
        inventoryLogs.deleteByVariant_Id(id);inventoryLogs.flush();variants.delete(variant);variants.flush();
    }
    // Lưu thông tin lookup
    @Transactional
    public void saveLookup(String kind, LookupForm form) {
        String value = form.getValue() != null ? form.getValue().trim() : "";
        if (value.isBlank()) {
            if ("sizes".equals(kind)) throw new CatalogValidationException("value", "Vui lòng nhập kích cỡ kích cỡ.");
            if ("materials".equals(kind)) throw new CatalogValidationException("value", "Vui lòng nhập tên chất liệu.");
            throw new CatalogValidationException("value", "Vui lòng nhập tên thương hiệu.");
        }
        if ("sizes".equals(kind)) {
            if (value.length() > 10) throw new CatalogValidationException("value", "Kích cỡ kích cỡ tối đa 10 ký tự.");
            if (sizes.existsBySizeValueIgnoreCaseAndIdNot(value, form.getId() == null ? -1 : form.getId()))
                throw new CatalogValidationException("value", "Kích cỡ kích cỡ đã tồn tại.");
            Size size = form.getId() == null ? new Size() : sizes.findById(form.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            size.setSizeValue(value);
            if (form.getId() == null) size.setStatus(form.getStatus() != null ? form.getStatus() : true);
            else if (form.getStatus() != null) size.setStatus(form.getStatus());
            sizes.saveAndFlush(size);
        } else if ("materials".equals(kind)) {
            if (value.length() > 100) throw new CatalogValidationException("value", "Tên chất liệu tối đa 100 ký tự.");
            if (materials.existsByNameIgnoreCaseAndIdNot(value, form.getId() == null ? -1 : form.getId()))
                throw new CatalogValidationException("value", "Tên chất liệu đã tồn tại.");
            Material material = form.getId() == null ? new Material() : materials.findById(form.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            material.setName(value); material.setStatus(Boolean.TRUE.equals(form.getStatus())); materials.saveAndFlush(material);
        } else {
            if (value.length() > 100) throw new CatalogValidationException("value", "Tên thương hiệu tối đa 100 ký tự.");
            if (categories.existsByNameIgnoreCaseAndIdNot(value, form.getId() == null ? -1 : form.getId()))
                throw new CatalogValidationException("value", "Tên thương hiệu đã tồn tại.");
            Category category = form.getId() == null ? new Category() : categories.findById(form.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            category.setName(value); category.setStatus(Boolean.TRUE.equals(form.getStatus())); categories.saveAndFlush(category);
        }
    }
    // Xóa lookup
    @Transactional
    public String deleteLookup(String kind, Integer id) {
        if ("sizes".equals(kind)) {
            if (variants.existsBySize_Id(id)) return "Không thể xóa kích cỡ đang được biến thể tham chiếu.";
            sizes.deleteById(id); sizes.flush(); return "Đã xóa kích cỡ.";
        }
        if ("materials".equals(kind)) {
            if (variants.existsByMaterial_Id(id)) return "Không thể xóa chất liệu đang được biến thể tham chiếu.";
            materials.deleteById(id); materials.flush(); return "Đã xóa chất liệu.";
        }
        if (products.existsByCategory_Id(id)) return "Không thể xóa thương hiệu đang được sản phẩm tham chiếu.";
        categories.deleteById(id); categories.flush(); return "Đã xóa thương hiệu.";
    }
}
