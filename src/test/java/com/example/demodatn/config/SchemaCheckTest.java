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
        actual.remove("status");
        assertEquals(List.of("Thiếu cột dbo.sizes.status — 022_kich_co_trang_thai.sql"),
                SchemaCheck.missing(required, Map.of("sizes", actual)));
        assertTrue(SchemaCheck.missing(required, required).isEmpty());
    }
    @Test void missingTableNamesItsMigrationAndMissingColumnsAreAllReported() {
        var required = SchemaCheck.requiredColumns(List.of(ShippingAddress.class));
        assertEquals(Set.of("id","customer_id","receiver_name","phone","address","is_default","sort_order","created_at","province_id","ward_id","street_address","latitude","longitude","coordinate_source"), required.get("shipping_addresses"));
        assertEquals(List.of("Thiếu bảng dbo.shipping_addresses — 009_dia_chi_nhan_hang.sql"), SchemaCheck.missing(required, Map.of()));
        var missing = SchemaCheck.missing(required, Map.of("shipping_addresses", Set.of("id")));
        assertEquals(13, missing.size());
        assertTrue(missing.stream().anyMatch(line->line.contains("province_id") && line.contains("015_theo_doi_giao_hang.sql")));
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
        actual.get("chat_conversations").remove("session_token_hash");actual.get("chat_messages").remove("ip_address");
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
        actual.get("shipping_settings").remove("province_id");
        actual.get("shipping_settings").remove("ward_id");
        actual.get("shipping_settings").remove("updated_by_user_id");
        actual.get("admin_chat_conversations").remove("user_id");
        actual.get("admin_chat_messages").remove("faq_id");
        actual.get("admin_chat_audit").remove("user_id");
        actual.get("admin_chat_audit").remove("conversation_id");
        actual.get("chatbot_faq").remove("created_by_user_id");
        actual.get("chat_messages").remove("faq_id");
        var missing = SchemaCheck.missing(required, actual);
        assertEquals(9, missing.size());
        assertTrue(missing.stream().allMatch(message -> message.contains("029_lien_ket_khoa_ngoai_day_du.sql")));
    }
}
