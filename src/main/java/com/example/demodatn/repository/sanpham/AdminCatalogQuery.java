package com.example.demodatn.repository.sanpham;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

// Repository truy vấn cơ sở dữ liệu cho AdminCatalogQuery
@Repository @RequiredArgsConstructor
public class AdminCatalogQuery {
    private final JdbcTemplate jdbc;
    private final com.example.demodatn.util.Pagination pagination;
    private final com.example.demodatn.service.donhang.PosStockReservationService stockReservations;

    // Xử lý chức năng pattern
    private static String likePattern(String raw) {
        return "%" + raw.trim().replace("!","!!").replace("%","!%").replace("_","!_").replace("[","![") + "%";
    }

    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword, Integer category, Boolean status, String sort, Object page) {
        return products(keyword,category,status,sort,page,null,null,null,null);
    }
    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword, Integer category, Boolean status, String sort, Object page, Integer materialId) {
        return products(keyword,category,status,sort,page,materialId,null,null,null);
    }
    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword,Integer category,Boolean status,String sort,Object page,Integer materialId,Integer soleId) {
        return products(keyword,category,status,sort,page,materialId,soleId,null,null);
    }
    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword,Integer category,Boolean status,String sort,Object page,Integer materialId,Integer soleId,BigDecimal minPrice,BigDecimal maxPrice) {
        return products(keyword,category,status,sort,page,materialId,soleId,minPrice,maxPrice,null);
    }
    // Xử lý chức năng with stock
    public Page<Map<String,Object>> productsWithStock(String keyword, Integer category, Boolean status, String sort, Object page, String stockStatus, int threshold) {
        return products(keyword,category,status,sort,page,null,null,null,null,null,stockStatus,threshold);
    }
    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword,Integer category,Boolean status,String sort,Object page,Integer materialId,Integer soleId,BigDecimal minPrice,BigDecimal maxPrice,Integer colorId) {
        return products(keyword,category,status,sort,page,materialId,soleId,minPrice,maxPrice,colorId,null,10);
    }
    // Xử lý chức năng products
    public Page<Map<String,Object>> products(String keyword,Integer category,Boolean status,String sort,Object page,Integer materialId,Integer soleId,BigDecimal minPrice,BigDecimal maxPrice,Integer colorId,String stockStatus,int threshold) {
        String joinV = " LEFT JOIN (SELECT product_id,MIN(price) AS price,MAX(price) AS max_price,SUM(CASE WHEN status=1 THEN CAST(quantity AS bigint) ELSE 0 END) AS stock,COUNT_BIG(*) AS variant_count FROM product_variants GROUP BY product_id) v ON v.product_id=p.id";
        String where = " WHERE 1=1";
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where += " AND (p.name LIKE ? ESCAPE '!' OR p.code LIKE ? ESCAPE '!')";
            String pattern = likePattern(keyword);
            args.add(pattern); args.add(pattern);
        }
        if (category != null) { where += " AND p.category_id=?"; args.add(category); }
        if (status != null) { where += " AND p.status=?"; args.add(status); }
        if (materialId != null || soleId != null || colorId != null) {
            where += " AND EXISTS (SELECT 1 FROM product_variants mv WHERE mv.product_id=p.id AND mv.status=1";
            if(materialId!=null){where+=" AND mv.material_id=?";args.add(materialId);}
            if(soleId!=null){where+=" AND mv.sole_id=?";args.add(soleId);}
            if(colorId!=null){where+=" AND mv.color_id=?";args.add(colorId);}
            where+=")";
        }
        if (minPrice != null) { where += " AND v.price >= ?"; args.add(minPrice); }
        if (maxPrice != null) { where += " AND v.price <= ?"; args.add(maxPrice); }
        if (stockStatus != null && !stockStatus.isBlank() && !"ALL".equalsIgnoreCase(stockStatus)) {
            if ("IN_STOCK".equalsIgnoreCase(stockStatus)) {
                where += " AND COALESCE(v.stock,0) > ?";
                args.add(threshold);
            } else if ("LOW_STOCK".equalsIgnoreCase(stockStatus)) {
                where += " AND COALESCE(v.stock,0) > 0 AND COALESCE(v.stock,0) <= ?";
                args.add(threshold);
            } else if ("OUT_OF_STOCK".equalsIgnoreCase(stockStatus)) {
                where += " AND COALESCE(v.stock,0) = 0";
            }
        }
        String countSql = "SELECT COUNT_BIG(*) FROM products p" + joinV + where;
        String order = switch(sort == null ? "newest" : sort) {
            case "name" -> "p.name ASC,p.id DESC"; case "code" -> "p.code ASC,p.id DESC";
            case "price_asc" -> "v.price ASC,p.id DESC"; case "price_desc" -> "v.price DESC,p.id DESC";
            case "stock" -> "COALESCE(v.stock,0) ASC,p.id DESC"; default -> "p.id DESC";
        };
        String sql = "SELECT p.*,c.name AS category_name,v.price,v.max_price,COALESCE(v.variant_count,0) AS variant_count,COALESCE(v.stock,0) AS stock FROM products p LEFT JOIN categories c ON c.id=p.category_id" + joinV + where + " ORDER BY " + order;
        Page<Map<String,Object>> result = pagination.sql(jdbc,sql,countSql,args,page);
        if (!result.isEmpty()) {
            var ids = result.getContent().stream().map(p -> p.get("id")).toList();
            String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(),"?"));
            for(String[] attr:java.util.List.of(new String[]{"materials","material_id","material_names"},new String[]{"colors","color_id","color_names"},new String[]{"soles","sole_id","sole_names"})) {
                var rows=jdbc.queryForList("SELECT DISTINCT v.product_id,a.name FROM product_variants v JOIN "+attr[0]+" a ON a.id=v."+attr[1]+" WHERE v.status=1 AND v.product_id IN ("+placeholders+") ORDER BY a.name",ids.toArray());
                for(var product:result) {
                    var names=rows.stream().filter(r->r.get("product_id").equals(product.get("id"))).map(r->r.get("name").toString()).toList();
                    product.put(attr[2],String.join(", ",names.stream().limit(3).toList())+(names.size()>3?" +"+(names.size()-3):""));
                    product.put(attr[2].replace("_names","_labels"),names.stream().limit(3).toList());
                    product.put(attr[2].replace("_names","_extra"),Math.max(0,names.size()-3));
                }
            }
            Map<Integer, Integer> reserved = stockReservations.reservedMap();
            if (!reserved.isEmpty()) {
                var vRows = jdbc.queryForList("SELECT id, product_id, quantity FROM product_variants WHERE status=1 AND product_id IN (" + placeholders + ")", ids.toArray());
                Map<Object, Long> availByProduct = new HashMap<>();
                for (var vr : vRows) {
                    int vid = ((Number) vr.get("id")).intValue();
                    int qty = vr.get("quantity") != null ? ((Number) vr.get("quantity")).intValue() : 0;
                    long avail = Math.max(0L, qty - reserved.getOrDefault(vid, 0));
                    availByProduct.merge(vr.get("product_id"), avail, Long::sum);
                }
                for (var product : result) {
                    product.put("stock", availByProduct.getOrDefault(product.get("id"), 0L));
                }
            }
        }
        return result;
    }

    // Xử lý chức năng stock
    public Long productStock(Integer id) {
        Map<Integer, Integer> reserved = stockReservations.reservedMap();
        var rows = jdbc.queryForList("SELECT id, quantity FROM product_variants WHERE status=1 AND product_id=?", id);
        long total = 0L;
        for (var r : rows) {
            int vid = ((Number) r.get("id")).intValue();
            int qty = r.get("quantity") != null ? ((Number) r.get("quantity")).intValue() : 0;
            total += Math.max(0L, qty - reserved.getOrDefault(vid, 0));
        }
        return total;
    }
    // Xử lý chức năng variants
    public List<Map<String,Object>> variants(Integer productId, String stock, int threshold) {
        return variantsPage(productId,stock,threshold,0).getContent();
    }
    // Xử lý chức năng page
    public Page<Map<String,Object>> variantsPage(Integer productId, String stock, int threshold, Object page) {
        return variantsPage(productId,stock,threshold,page,null,null,null,null,null);
    }
    // Xử lý chức năng page
    public Page<Map<String,Object>> variantsPage(Integer productId, String stock, int threshold, Object page, Integer materialId) {
        return variantsPage(productId,stock,threshold,page,materialId,null,null,null,null);
    }
    // Xử lý chức năng page
    public Page<Map<String,Object>> variantsPage(Integer productId, String stock, int threshold, Object page, Integer materialId, Integer sizeId, Boolean status, String keyword, Integer categoryId) {
        return variantsPage(productId,stock,threshold,page,materialId,sizeId,status,keyword,categoryId,null,null);
    }
    // Xử lý chức năng page
    public Page<Map<String,Object>> variantsPage(Integer productId, String stock, int threshold, Object page, Integer materialId, Integer sizeId, Boolean status, String keyword, Integer categoryId,Integer colorId,Integer soleId) {
        String sql = "SELECT v.code AS variant_code,v.id,v.product_id,v.size_id,v.material_id,v.color_id,v.sole_id,p.code,p.name,s.size_value,m.name AS material_name,cl.name AS color_name,cl.hex_code AS color_hex,sole.name AS sole_name,v.price,v.quantity,v.status,CAST(CASE WHEN EXISTS(SELECT 1 FROM order_details od WHERE od.product_variant_id=v.id) OR EXISTS(SELECT 1 FROM pos_held_items hi WHERE hi.variant_id=v.id) THEN 0 ELSE 1 END AS bit) AS can_delete FROM product_variants v JOIN products p ON p.id=v.product_id JOIN sizes s ON s.id=v.size_id JOIN materials m ON m.id=v.material_id JOIN colors cl ON cl.id=v.color_id JOIN soles sole ON sole.id=v.sole_id WHERE 1=1";
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql += " AND (p.code LIKE ? ESCAPE '!' OR p.name LIKE ? ESCAPE '!' OR s.size_value LIKE ? ESCAPE '!' OR m.name LIKE ? ESCAPE '!' OR v.code LIKE ? ESCAPE '!')";
            String pattern = likePattern(keyword);
            args.add(pattern); args.add(pattern); args.add(pattern); args.add(pattern); args.add(pattern);
        }
        if (categoryId != null) { sql += " AND p.category_id=?"; args.add(categoryId); }
        if (materialId != null) { sql += " AND v.material_id=?"; args.add(materialId); }
        if(colorId!=null){sql+=" AND v.color_id=?";args.add(colorId);}
        if(soleId!=null){sql+=" AND v.sole_id=?";args.add(soleId);}
        if (sizeId != null) { sql += " AND v.size_id=?"; args.add(sizeId); }
        if (productId != null) { sql += " AND v.product_id=?"; args.add(productId); }
        if (status != null) { sql += " AND v.status=?"; args.add(status); }
        if ("in".equals(stock)) { sql += " AND v.quantity > ?"; args.add(threshold); }
        if ("low".equals(stock)) { sql += " AND v.quantity > 0 AND v.quantity <= ?"; args.add(threshold); }
        if ("out".equals(stock)) sql += " AND v.quantity=0";
        Page<Map<String,Object>> pageResult = pagination.sql(jdbc,sql+" ORDER BY p.id DESC,s.size_value,v.id","SELECT COUNT_BIG(*) "+sql.substring(sql.indexOf("FROM product_variants")),args,page);
        Map<Integer, Integer> reserved = stockReservations.reservedMap();
        if (!reserved.isEmpty() && !pageResult.isEmpty()) {
            for (var row : pageResult.getContent()) {
                int vid = ((Number) row.get("id")).intValue();
                int qty = row.get("quantity") != null ? ((Number) row.get("quantity")).intValue() : 0;
                row.put("quantity", Math.max(0, qty - reserved.getOrDefault(vid, 0)));
            }
        }
        return pageResult;
    }

    // Xử lý chức năng history
    public List<Map<String,Object>> history(Integer variantId){return history(variantId,0).getContent();}
    // Xử lý chức năng history
    public Page<Map<String,Object>> history(Integer variantId,Object page) { return history(variantId,page,null,null,null,null,null,null); }
    // Xử lý chức năng history
    public Page<Map<String,Object>> history(Integer variantId,Object page,Integer materialId) { return history(variantId,page,materialId,null,null,null,null,null); }
    // Xử lý chức năng history
    public Page<Map<String,Object>> history(Integer variantId,Object page,Integer materialId,String changeType,LocalDate fromDate,LocalDate toDate,String actor,String keyword) {
        return history(variantId,page,materialId,changeType,fromDate,toDate,actor,keyword,null,null);
    }
    // Xử lý chức năng history
    public Page<Map<String,Object>> history(Integer variantId,Object page,Integer materialId,String changeType,LocalDate fromDate,LocalDate toDate,String actor,String keyword,Integer colorId,Integer soleId) {
        String from=" FROM inventory_logs l JOIN product_variants v ON v.id=l.variant_id JOIN products p ON p.id=v.product_id JOIN sizes s ON s.id=v.size_id JOIN materials m ON m.id=v.material_id JOIN colors cl ON cl.id=v.color_id JOIN soles sole ON sole.id=v.sole_id WHERE 1=1 ";
        List<Object> args=new ArrayList<>();
        if(variantId!=null){from+=" AND l.variant_id=? ";args.add(variantId);}
        if(colorId!=null){from+=" AND v.color_id=? ";args.add(colorId);}
        if(soleId!=null){from+=" AND v.sole_id=? ";args.add(soleId);}
        if(materialId!=null){from+=" AND v.material_id=? ";args.add(materialId);}
        if(keyword!=null && !keyword.isBlank()) {
            from+=" AND (p.code LIKE ? ESCAPE '!' OR p.name LIKE ? ESCAPE '!' OR l.reason LIKE ? ESCAPE '!' OR v.code LIKE ? ESCAPE '!') ";
            String pattern=likePattern(keyword);
            args.add(pattern);args.add(pattern);args.add(pattern);args.add(pattern);
        }
        if("INCREASE".equals(changeType)){from+=" AND l.quantity_change > 0 ";}
        else if("DECREASE".equals(changeType)){from+=" AND l.quantity_change < 0 ";}
        else if("UNCHANGED".equals(changeType)){from+=" AND l.quantity_change = 0 ";}
        if(fromDate!=null){from+=" AND l.created_at >= ? ";args.add(fromDate.atStartOfDay());}
        if(toDate!=null){from+=" AND l.created_at < ? ";args.add(toDate.plusDays(1).atStartOfDay());}
        if(actor!=null && !actor.isBlank()){from+=" AND l.actor = ? ";args.add(actor.trim());}
        return pagination.sql(jdbc,"SELECT l.*,v.code AS variant_code,p.code,p.name,s.size_value,m.name AS material_name,cl.name AS color_name,sole.name AS sole_name"+from+" ORDER BY l.created_at DESC,l.id DESC","SELECT COUNT_BIG(*)"+from,args,page);
    }

    // Xử lý chức năng history actors
    public List<String> distinctHistoryActors() {
        return jdbc.queryForList("SELECT DISTINCT actor FROM inventory_logs WHERE actor IS NOT NULL AND LTRIM(RTRIM(actor)) <> '' ORDER BY actor", String.class);
    }
}
