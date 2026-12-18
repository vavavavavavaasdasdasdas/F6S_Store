package com.example.demodatn.config;

import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import java.lang.reflect.Modifier;
import java.sql.SQLException;
import java.util.*;

/** Read-only preflight runs before Hibernate validation and reports all missing mappings together. */
@Component @RequiredArgsConstructor @Slf4j
public class SchemaCheck implements BeanPostProcessor {
    private final ObjectProvider<DataSource> dataSource;

    // Xử lý chức năng process before initialization
    @Override
    public Object postProcessBeforeInitialization(Object bean, String name) {
        if (!(bean instanceof LocalContainerEntityManagerFactoryBean)) return bean;
        try (var connection = dataSource.getObject().getConnection()) {
            Map<String,Set<String>> actual = new TreeMap<>();
            try (var columns = connection.getMetaData().getColumns(connection.getCatalog(), "dbo", "%", "%")) {
                while (columns.next()) actual.computeIfAbsent(columns.getString("TABLE_NAME").toLowerCase(Locale.ROOT), k -> new TreeSet<>())
                        .add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
            var scanner = new ClassPathScanningCandidateComponentProvider(false);
            scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
            var types = new ArrayList<Class<?>>();
            for (var candidate : scanner.findCandidateComponents("com.example.demodatn.entity"))
                types.add(Class.forName(candidate.getBeanClassName()));
            var required=requiredColumns(types);required.put("chat_action_audit",Set.of("id","conversation_id","user_id","actor_name","action","created_at"));required.put("chat_mail_log",Set.of("id","conversation_id","message_id","status","created_at"));
            var missing = missing(required, actual);
            if (!missing.isEmpty()) {
                missing.forEach(item -> log.error("SCHEMA_CHECK: {}", item));
                throw new IllegalStateException("Schema chưa đầy đủ: " + String.join("; ", missing)
                        + ". Áp dụng script được liệt kê trên đúng database trước khi khởi động.");
            }
        } catch (SQLException | ClassNotFoundException error) {
            log.error("SCHEMA_CHECK: Không đọc được metadata schema; không thay đổi database.", error);
            throw new IllegalStateException("Không kiểm tra được schema database.", error);
        }
        return bean;
    }

    static Map<String,Set<String>> requiredColumns(Collection<Class<?>> types) {
        Map<String,Set<String>> result = new TreeMap<>();
        for (Class<?> type : types) {
            Table mapping = type.getAnnotation(Table.class);
            String table = mapping == null || mapping.name().isBlank() ? snake(type.getSimpleName()) : mapping.name();
            Set<String> columns = result.computeIfAbsent(table.toLowerCase(Locale.ROOT), k -> new TreeSet<>());
            for (Class<?> parent = type; parent != null && parent != Object.class; parent = parent.getSuperclass()) {
                for (var field : parent.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())
                            || field.isAnnotationPresent(Transient.class) || field.isAnnotationPresent(OneToMany.class)
                            || field.isAnnotationPresent(ManyToMany.class) || field.isAnnotationPresent(ElementCollection.class)) continue;
                    var column = field.getAnnotation(Column.class);
                    var join = field.getAnnotation(JoinColumn.class);
                    String name = join != null && !join.name().isBlank() ? join.name()
                            : column != null && !column.name().isBlank() ? column.name() : snake(field.getName());
                    columns.add(name.toLowerCase(Locale.ROOT));
                }
            }
        }
        return result;
    }

    static List<String> missing(Map<String,Set<String>> required, Map<String,Set<String>> actual) {
        var missing = new ArrayList<String>();
        required.forEach((table, columns) -> {
            if (!actual.containsKey(table)) missing.add("Thiếu bảng dbo." + table + " — " + migration(table, ""));
            else columns.stream().filter(column -> !actual.get(table).contains(column))
                    .forEach(column -> missing.add("Thiếu cột dbo." + table + "." + column + " — " + migration(table, column)));
        });
        return missing;
    }

    // Xử lý chức năng migration
    private static String migration(String table, String column) {
        if ((table.equals("shipping_settings") && java.util.Set.of("province_id", "ward_id", "updated_by_user_id").contains(column))
                || (table.equals("admin_chat_conversations") && column.equals("user_id"))
                || (table.equals("admin_chat_audit") && java.util.Set.of("user_id", "conversation_id").contains(column))
                || (table.equals("chatbot_faq") && column.equals("created_by_user_id"))
                || (java.util.Set.of("chat_messages", "admin_chat_messages").contains(table) && column.equals("faq_id")))
            return "029_lien_ket_khoa_ngoai_day_du.sql";
        if(java.util.Set.of("chat_action_audit","chat_mail_log").contains(table)||table.equals("chat_conversations")&&java.util.Set.of("assigned_user_id","legacy_ticket_id","last_customer_seen_at","last_mail_at").contains(column))return "028_hop_thu_nhan_vien.sql";
        if(java.util.Set.of("admin_chat_audit", "admin_chat_conversations", "admin_chat_messages").contains(table) || (table.equals("chatbot_faq") && column.equals("audience"))) return "026_tro_ly_admin.sql";
        if(table.equals("chat_messages") && column.equals("ip_address"))return "027_chat_ho_tro_thoi_gian_thuc.sql";
        if(java.util.Set.of("chat_conversations","chat_messages").contains(table) && java.util.Set.of("session_token_hash","code","customer_id","full_name","contact","status","employee_id","last_message_at","customer_unread","staff_unread","has_staff","waiting_for_staff","sender_type","sender_id","message_type","attachment","seen_at","client_id").contains(column))return "027_chat_ho_tro_thoi_gian_thuc.sql";
        if(java.util.Set.of("chatbot_faq", "support_tickets", "chat_conversations", "chat_messages").contains(table)) return "025_chatbot_va_phieu_ho_tro.sql";
        if("order_mail_log".equals(table) || (table.equals("pos_held_orders") && java.util.Set.of("is_delivery", "delivery_info").contains(column))) return "024_pos_giao_hang_va_order_mail_log.sql";
        if(table.equals("orders") && java.util.Set.of("cash_amount","transfer_amount","payment_note").contains(column)) return "023_thanh_toan_ket_hop_pos.sql";
        if(table.equals("sizes") && column.equals("status"))return "022_kich_co_trang_thai.sql";
        if(java.util.Set.of("reviews","favorites").contains(table)||column.startsWith("danh_gia_"))return "021_danh_gia_yeu_thich.sql";
        if(table.equals("pos_held_orders")&&java.util.Set.of("order_type","delivery_data").contains(column))return "020_hoa_don_ban_online.sql";
        if(column.equals("code") && java.util.Set.of("categories","sizes","materials","colors","soles","product_variants","promotions").contains(table))return "017_khung_admin_ma_doi_tuong.sql";
        if(java.util.Set.of("citizen_id","date_of_birth","gender","must_change_password","credential_mail_failed","credential_mail_window","credential_mail_count","credential_mail_pending_until").contains(column))return "011_can_cuoc_tai_khoan_email.sql";
        if(java.util.Set.of("wards","shipping_settings").contains(table) || java.util.Set.of("admin_code","ward_id","street_address","latitude","longitude","coordinate_source","distance_km","is_free_ship","shipping_policy_version","shipping_note","order_source","sales_note","shipping_province_code","shipping_ward_code","shipping_ward_name","shipping_address_snapshot").contains(column))return "016_dia_chi_phi_ship_don_online.sql";
        if(java.util.Set.of("provinces","shipping_zones","order_status_history").contains(table) || java.util.Set.of("province_id","province_name","estimated_from","estimated_to","delivered_on").contains(column))return "015_theo_doi_giao_hang.sql";
        if(column.equals("payment_reference"))return "014_tham_chieu_thanh_toan.sql";
        if(table.equals("colors") || column.equals("color_id") || column.equals("color_name") || column.equals("sole_name") || (table.equals("product_variants") && column.equals("sole_id")))return "013_mau_sac_bien_the.sql";
        if(table.equals("soles") || column.equals("sole_id"))return "010_de_giay.sql";
        if (table.equals("shipping_addresses")) return "009_dia_chi_nhan_hang.sql";
        if (table.equals("product_images")) return "004_anh_san_pham.sql";
        if (table.equals("materials") || column.equals("material_id") || column.equals("material_name")) return "005_chat_lieu.sql";
        if (table.equals("orders") && column.equals("stock_deducted")) return "006_luat_ton_kho.sql";
        return "shopgiay.sql (schema gốc)";
    }

    // Xử lý chức năng snake
    private static String snake(String name) {
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
