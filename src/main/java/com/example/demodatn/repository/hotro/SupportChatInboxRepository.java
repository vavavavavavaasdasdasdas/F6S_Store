package com.example.demodatn.repository.hotro;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.example.demodatn.repository.donhang.RevenueCondition;
import java.util.*;
// Repository truy vấn cơ sở dữ liệu cho SupportChatInboxRepository
@Repository @RequiredArgsConstructor
public class SupportChatInboxRepository {
    private final JdbcTemplate jdbc;
    private static final String ELIGIBLE="(c.customer_id IS NOT NULL OR c.legacy_customer_id IS NULL OR c.legacy_ticket_id IS NOT NULL)";
    private static final String SEARCH=" AND (c.code LIKE ? ESCAPE '!' OR c.full_name LIKE ? ESCAPE '!' OR c.contact LIKE ? ESCAPE '!' OR EXISTS(SELECT 1 FROM customers k WHERE k.id=COALESCE(c.customer_id,c.legacy_customer_id) AND (k.full_name LIKE ? ESCAPE '!' OR k.phone LIKE ? ESCAPE '!' OR k.email LIKE ? ESCAPE '!')) OR EXISTS(SELECT 1 FROM chat_messages m WHERE m.conversation_id=c.id AND m.content LIKE ? ESCAPE '!'))";
    // Xử lý chức năng keyword
    private String keyword(String q){return "%"+q.trim().replace("!","!!").replace("%","!%").replace("_","!_")+"%";}
    // Hiển thị danh sách list
    public List<Map<String,Object>> list(String q,String tab,int page,int user){
        String filter=switch(tab){case "unread"->" AND c.staff_unread>0";case "unassigned"->" AND c.assigned_user_id IS NULL AND c.status<>N'DA_DONG'";case "mine"->" AND c.assigned_user_id="+user;case "closed"->" AND c.status=N'DA_DONG'";case "all"->"";default->throw new IllegalArgumentException("Bộ lọc không hợp lệ.");};
        String k=keyword(q);
        return jdbc.queryForList("SELECT c.id,c.code code,CASE WHEN k.user_id IS NOT NULL THEN k.full_name ELSE c.full_name END name,c.contact contact,c.status status,c.last_message_at lastAt,c.staff_unread unread,CASE WHEN k.user_id IS NOT NULL THEN k.id END customerId,c.assigned_user_id assignedUserId,COALESCE(e.full_name,u.username) assignedName,COALESCE((SELECT TOP 1 CASE WHEN m.message_type=N'ANH' THEN N'[Ảnh]' WHEN m.message_type=N'SAN_PHAM' THEN N'[Sản phẩm]' WHEN m.message_type=N'DON_HANG' THEN N'[Đơn hàng]' ELSE LEFT(m.content,120) END FROM chat_messages m WHERE m.conversation_id=c.id ORDER BY m.id DESC),N'') preview FROM chat_conversations c LEFT JOIN customers k ON k.id=COALESCE(c.customer_id,c.legacy_customer_id) LEFT JOIN users u ON u.id=c.assigned_user_id LEFT JOIN employees e ON e.user_id=u.id WHERE "+ELIGIBLE+SEARCH+filter+" ORDER BY c.last_message_at DESC,c.id DESC OFFSET ? ROWS FETCH NEXT 21 ROWS ONLY",k,k,k,k,k,k,k,Math.max(0,Math.min(page,10000))*20);
    }
    // Xử lý chức năng counts
    public Map<String,Object> counts(String q,int user){String k=keyword(q);return jdbc.queryForMap("SELECT COUNT(*) total,COALESCE(SUM(CASE WHEN c.staff_unread>0 THEN 1 ELSE 0 END),0) unread,COALESCE(SUM(CASE WHEN c.assigned_user_id IS NULL AND c.status<>N'DA_DONG' THEN 1 ELSE 0 END),0) unassigned,COALESCE(SUM(CASE WHEN c.assigned_user_id=? THEN 1 ELSE 0 END),0) mine,COALESCE(SUM(CASE WHEN c.status=N'DA_DONG' THEN 1 ELSE 0 END),0) closed,COALESCE(SUM(c.staff_unread),0) unreadMessages FROM chat_conversations c WHERE "+ELIGIBLE+SEARCH,user,k,k,k,k,k,k,k);}
    // Xem chi tiết detail
    public Map<String,Object> detail(long id){return jdbc.queryForMap("SELECT c.id,c.code code,CASE WHEN k.user_id IS NOT NULL THEN k.full_name ELSE c.full_name END name,c.contact contact,c.status status,c.assigned_user_id assignedUserId,COALESCE(e.full_name,u.username) assignedName,CASE WHEN k.user_id IS NOT NULL THEN k.id END customerId,COALESCE(CASE WHEN k.user_id IS NOT NULL THEN k.phone END,CASE WHEN c.contact NOT LIKE '%@%' THEN c.contact END) phone,COALESCE(CASE WHEN k.user_id IS NOT NULL THEN k.email END,CASE WHEN c.contact LIKE '%@%' THEN c.contact END) email FROM chat_conversations c LEFT JOIN customers k ON k.id=COALESCE(c.customer_id,c.legacy_customer_id) LEFT JOIN users u ON u.id=c.assigned_user_id LEFT JOIN employees e ON e.user_id=u.id WHERE c.id=?",id);}
    // Xử lý chức năng metrics
    public Map<String,Object> metrics(int customer){return jdbc.queryForMap("SELECT COUNT(*) ordersCount,COALESCE(SUM(CASE WHEN "+RevenueCondition.SQL+" THEN "+RevenueCondition.AMOUNT+" ELSE 0 END),0) spending FROM orders o WHERE o.customer_id=?",customer);}
    // Xử lý chức năng orders
    public List<Map<String,Object>> orders(int customer){return jdbc.queryForList("SELECT TOP 5 o.id,o.order_code code,o.final_amount total,i.id invoiceId FROM orders o LEFT JOIN invoices i ON i.order_id=o.id WHERE o.customer_id=? ORDER BY o.created_at DESC,o.id DESC",customer);}
    // Xử lý chức năng invoice
    public Integer invoice(int order){var ids=jdbc.queryForList("SELECT id FROM invoices WHERE order_id=?",Integer.class,order);return ids.isEmpty()?null:ids.get(0);}
    // Xử lý chức năng products
    public List<Map<String,Object>> products(String q){String k=keyword(q);return jdbc.queryForList("SELECT TOP 12 p.id,p.code,p.name FROM products p WHERE p.status=1 AND EXISTS(SELECT 1 FROM product_variants v WHERE v.product_id=p.id AND v.status=1) AND (p.code LIKE ? ESCAPE '!' OR p.name LIKE ? ESCAPE '!') ORDER BY p.id DESC",k,k);}
    // Xử lý chức năng faq
    public List<Map<String,Object>> faq(){return jdbc.queryForList("SELECT question title,answer answer FROM chatbot_faq WHERE visible=1 AND audience='KHACH' ORDER BY id");}
    // Xử lý chức năng audit
    public List<Map<String,Object>> audit(long id){return jdbc.queryForList("SELECT a.id,a.actor_name actor,a.action action,a.created_at createdAt FROM chat_action_audit a LEFT JOIN users u ON u.id=a.user_id WHERE a.conversation_id=? ORDER BY a.id",id);}
}
