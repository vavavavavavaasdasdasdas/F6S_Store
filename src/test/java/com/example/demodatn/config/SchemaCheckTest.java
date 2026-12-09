package com.example.demodatn.config;

import com.example.demodatn.entity.khachhang.ShippingAddress;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import javax.sql.DataSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SchemaCheckTest {
    @Test void missingSizeStatusNamesTheIncrementalMigration() {
        var required = SchemaCheck.requiredColumns(List.of(com.example.demodatn.entity.sanpham.Size.class));
        var actual = new TreeSet<>(required.get("sizes"));
        actual.remove("trang_thai");
        assertEquals(List.of("Thiếu cột dbo.sizes.trang_thai — 022_kich_co_trang_thai.sql"),
                SchemaCheck.missing(required, Map.of("sizes", actual)));
        assertTrue(SchemaCheck.missing(required, required).isEmpty());
    }
    @Test void missingTableNamesItsMigrationAndMissingColumnsAreAllReported() {
        var required = SchemaCheck.requiredColumns(List.of(ShippingAddress.class));
        assertEquals(Set.of("id","customer_id","ten_nguoi_nhan","so_dien_thoai","dia_chi","la_mac_dinh","thu_tu","created_at","tinh_thanh_id","phuong_xa_id","so_nha_duong","latitude","longitude","nguon_toa_do"), required.get("dia_chi_nhan_hang"));
        assertEquals(List.of("Thiếu bảng dbo.dia_chi_nhan_hang — 009_dia_chi_nhan_hang.sql"), SchemaCheck.missing(required, Map.of()));
        var missing = SchemaCheck.missing(required, Map.of("dia_chi_nhan_hang", Set.of("id")));
        assertEquals(13, missing.size());
        assertTrue(missing.stream().anyMatch(line->line.contains("tinh_thanh_id") && line.contains("015_theo_doi_giao_hang.sql")));
        assertEquals(5,missing.stream().filter(line->line.contains("016_dia_chi_phi_ship_don_online.sql")).count());
        assertEquals(7,missing.stream().filter(line->line.contains("009_dia_chi_nhan_hang.sql")).count());
    }

    @Test void completeSchemaHasNoErrorsAndUnrelatedBeansDoNotOpenAConnection() {
        var required = SchemaCheck.requiredColumns(List.of(ShippingAddress.class));
        assertTrue(SchemaCheck.missing(required, required).isEmpty());
        var provider = new StaticListableBeanFactory().getBeanProvider(DataSource.class);
        var checker = new SchemaCheck(provider);
        Object bean = new Object();
        assertSame(bean, checker.postProcessBeforeInitialization(bean, "ordinaryBean"));
    }
    @org.junit.jupiter.api.Test void chatMissingSecurityAndMessageColumnsPointTo027(){
        var types=java.util.List.<Class<?>>of(com.example.demodatn.entity.hotro.ChatConversation.class,com.example.demodatn.entity.hotro.ChatMessage.class);
        var required=SchemaCheck.requiredColumns(types);
        var actual=new java.util.HashMap<String,java.util.Set<String>>();required.forEach((table,cols)->actual.put(table,new java.util.HashSet<>(cols)));
        actual.get("chat_hoi_thoai").remove("session_token_hash");actual.get("chat_tin_nhan").remove("ip_address");
        var missing=SchemaCheck.missing(required,actual);org.junit.jupiter.api.Assertions.assertEquals(2,missing.size());org.junit.jupiter.api.Assertions.assertTrue(missing.stream().allMatch(message->message.contains("027_chat_ho_tro_thoi_gian_thuc.sql")));
    }
    @Test void missingForeignKeyLinkColumnsPointTo029() {
        var types = List.<Class<?>>of(
                com.example.demodatn.entity.donhang.ShippingSettings.class,
                com.example.demodatn.entity.hotro.AdminChatConversation.class,
                com.example.demodatn.entity.hotro.AdminChatMessage.class,
                com.example.demodatn.entity.hotro.AdminChatAudit.class,
                com.example.demodatn.entity.hotro.ChatbotFaq.class,
                com.example.demodatn.entity.hotro.ChatMessage.class
        );
        var required = SchemaCheck.requiredColumns(types);
        var actual = new HashMap<String, Set<String>>();
        required.forEach((table, cols) -> actual.put(table, new HashSet<>(cols)));
        actual.get("cau_hinh_phi_ship").remove("tinh_thanh_id");
        actual.get("cau_hinh_phi_ship").remove("phuong_xa_id");
        actual.get("cau_hinh_phi_ship").remove("updated_by_user_id");
        actual.get("admin_chat_hoi_thoai").remove("user_id");
        actual.get("admin_chat_tin_nhan").remove("faq_id");
        actual.get("admin_chat_audit").remove("user_id");
        actual.get("admin_chat_audit").remove("conversation_id");
        actual.get("chatbot_faq").remove("created_by_user_id");
        actual.get("chat_tin_nhan").remove("faq_id");
        var missing = SchemaCheck.missing(required, actual);
        assertEquals(9, missing.size());
        assertTrue(missing.stream().allMatch(message -> message.contains("029_lien_ket_khoa_ngoai_day_du.sql")));
    }
}
