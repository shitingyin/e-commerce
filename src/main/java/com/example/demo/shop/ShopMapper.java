package com.example.demo.shop;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;

/** 页面所需的 SQL 都集中在这里，参数使用 #{} 绑定，避免拼接 SQL。 */
@Mapper
public interface ShopMapper {

    @Select("SELECT id, typename FROM goodstype ORDER BY id")
    List<Map<String, Object>> categories();

    @Select("SELECT COUNT(*) FROM goods WHERE goodstype_id = #{id}")
    int countGoodsInCategory(@Param("id") long id);

    @Insert("INSERT INTO goodstype(typename) VALUES(#{typename})")
    int insertCategory(@Param("typename") String typename);

    @Update("UPDATE goodstype SET typename=#{typename} WHERE id=#{id}")
    int updateCategory(@Param("id") long id, @Param("typename") String typename);

    @Delete("DELETE FROM goodstype WHERE id=#{id}")
    int deleteCategory(@Param("id") long id);

    @Select({"<script>",
            "SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryid, t.typename, COALESCE(pc.click_count,0) AS clicks, COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount, fs.flash_price AS flashprice",
            "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id LEFT JOIN product_click pc ON pc.goodstable_id=g.id",
            "LEFT JOIN flash_sale fs ON fs.goodstable_id=g.id",
            "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id",
            "<where>",
            "<if test='q != null and q != \"\"'> AND REPLACE(LOWER(g.gname), ' ', '') LIKE LOWER(CONCAT('%', REPLACE(#{q}, ' ', ''), '%')) </if>",
            "<if test='categoryId != null'> AND g.goodstype_id=#{categoryId} </if>",
            "<if test='availableOnly'> AND g.gstore &gt; 0 </if>",
            "<if test='excludeFlash'> AND NOT EXISTS (SELECT 1 FROM flash_sale fs2 WHERE fs2.goodstable_id=g.id) </if>",
            "</where> ORDER BY g.id DESC LIMIT #{size} OFFSET #{offset}",
            "</script>"})
    List<Map<String, Object>> products(@Param("q") String q,
                                       @Param("categoryId") Long categoryId,
                                       @Param("availableOnly") boolean availableOnly,
                                       @Param("excludeFlash") boolean excludeFlash,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    @Select({"<script>", "SELECT COUNT(*) FROM goods g",
            "<where>",
            "<if test='q != null and q != \"\"'> AND REPLACE(LOWER(g.gname), ' ', '') LIKE LOWER(CONCAT('%', REPLACE(#{q}, ' ', ''), '%')) </if>",
            "<if test='categoryId != null'> AND g.goodstype_id=#{categoryId} </if>",
            "<if test='availableOnly'> AND g.gstore &gt; 0 </if>",
            "<if test='excludeFlash'> AND NOT EXISTS (SELECT 1 FROM flash_sale fs WHERE fs.goodstable_id=g.id) </if>",
            "</where>", "</script>"})
    int countProducts(@Param("q") String q,
                      @Param("categoryId") Long categoryId,
                      @Param("availableOnly") boolean availableOnly,
                      @Param("excludeFlash") boolean excludeFlash);

    @Select("SELECT g.id,g.gname,g.grprice,g.gpicture AS picture,g.isshow, "
            + "COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount "
            + "FROM goods g LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount "
            + "FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id "
            + "WHERE g.isshow=1 AND g.gstore>0 AND NOT EXISTS (SELECT 1 FROM flash_sale fs WHERE fs.goodstable_id=g.id) "
            + "ORDER BY g.id DESC LIMIT 4")
    List<Map<String, Object>> featuredProducts();

    @Select("SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryid, t.typename, "
            + "COALESCE(pc.click_count,0) AS clicks, fs.flash_price AS flashprice "
            + "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id "
            + "LEFT JOIN product_click pc ON pc.goodstable_id=g.id "
            + "LEFT JOIN flash_sale fs ON fs.goodstable_id=g.id WHERE g.id=#{id}")
    Map<String, Object> product(@Param("id") long id);

    @Insert("INSERT INTO product_click(goodstable_id,click_count,last_clicked_at) VALUES(#{productId},1,CURRENT_TIMESTAMP) "
            + "ON DUPLICATE KEY UPDATE click_count=click_count+1,last_clicked_at=CURRENT_TIMESTAMP")
    int recordProductClick(@Param("productId") long productId);

    @Insert("INSERT INTO user_product_click(busertable_id,goodstable_id,click_count,last_clicked_at) "
            + "VALUES(#{userId},#{productId},1,CURRENT_TIMESTAMP) "
            + "ON DUPLICATE KEY UPDATE click_count=click_count+1,last_clicked_at=CURRENT_TIMESTAMP")
    int recordUserProductClick(@Param("userId") long userId, @Param("productId") long productId);

    @Select("SELECT g.goodstype_id FROM user_product_click upc JOIN goods g ON g.id=upc.goodstable_id "
            + "WHERE upc.busertable_id=#{userId} GROUP BY g.goodstype_id "
            + "ORDER BY SUM(upc.click_count) DESC, MAX(upc.last_clicked_at) DESC LIMIT 1")
    Long favoriteCategoryByUser(@Param("userId") long userId);

    @Select({"<script>",
            "SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryid, t.typename, COALESCE(pc.click_count,0) AS clicks, COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount",
            "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id LEFT JOIN product_click pc ON pc.goodstable_id=g.id",
            "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id",
            "WHERE g.goodstype_id=#{categoryId} AND g.gstore > 0 AND NOT EXISTS (SELECT 1 FROM flash_sale fs2 WHERE fs2.goodstable_id=g.id)",
            "<if test='excludeId != null'> AND g.id != #{excludeId} </if>",
            "ORDER BY clicks DESC, g.id DESC LIMIT #{limit}",
            "</script>"})
    List<Map<String, Object>> recommendByCategory(@Param("categoryId") long categoryId,
                                                  @Param("excludeId") Long excludeId,
                                                  @Param("limit") int limit);

    @Select("SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryid, t.typename, "
            + "COALESCE(pc.click_count,0) AS clicks, COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount "
            + "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id LEFT JOIN product_click pc ON pc.goodstable_id=g.id "
            + "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id "
            + "WHERE g.gstore > 0 AND NOT EXISTS (SELECT 1 FROM flash_sale fs2 WHERE fs2.goodstable_id=g.id) "
            + "ORDER BY clicks DESC, g.id DESC LIMIT #{limit}")
    List<Map<String, Object>> popularProducts(@Param("limit") int limit);

    @Select({"<script>",
            "SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryid, t.typename, COALESCE(pc.click_count,0) AS clicks, COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount",
            "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id LEFT JOIN product_click pc ON pc.goodstable_id=g.id",
            "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id",
            "WHERE g.id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "AND NOT EXISTS (SELECT 1 FROM flash_sale fs2 WHERE fs2.goodstable_id=g.id)",
            "</script>"})
    List<Map<String, Object>> productsByIds(@Param("ids") List<Long> ids);

    @Insert("INSERT INTO goods(gname,goprice,grprice,gstore,gpicture,isshow,goodstype_id) "
            + "VALUES(#{gname},#{goprice},#{grprice},#{gstore},#{gpicture},#{isshow},#{categoryId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertProduct(Map<String, Object> product);

    @Update("UPDATE goods SET gname=#{gname},goprice=#{goprice},grprice=#{grprice},gstore=#{gstore},"
            + "gpicture=#{gpicture},isshow=#{isshow},goodstype_id=#{categoryId} WHERE id=#{id}")
    int updateProduct(Map<String, Object> product);

    @Delete("DELETE FROM goods WHERE id=#{id}")
    int deleteProduct(@Param("id") long id);

    @Select("SELECT id,bemail,bpwd FROM busertable WHERE bemail=#{email}")
    Map<String, Object> userByEmail(@Param("email") String email);

    @Select("SELECT id,bemail FROM busertable WHERE id=#{id}")
    Map<String, Object> userById(@Param("id") long id);

    @Insert("INSERT INTO busertable(bemail,bpwd) VALUES(#{email},#{password})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertUser(Map<String, Object> user);

    @Update("UPDATE busertable SET bpwd=#{password} WHERE id=#{id}")
    int updateUserPassword(@Param("id") long id, @Param("password") String password);

    @Select("SELECT id,aname,apwd FROM admin WHERE aname=#{name}")
    Map<String, Object> adminByName(@Param("name") String name);

    @Insert("INSERT INTO admin(aname,apwd) VALUES(#{name},#{password})")
    int insertAdmin(@Param("name") String name, @Param("password") String password);

    @Select("SELECT g.id,g.gname,COALESCE(fs.flash_price,g.grprice) AS grprice,g.gstore,g.gpicture,g.isshow "
            + "FROM goods g LEFT JOIN flash_sale fs ON fs.goodstable_id=g.id WHERE g.id=#{id}")
    Map<String, Object> productForCart(@Param("id") long id);

    @Insert("INSERT INTO cart(busertable_id,goodstable_id,shoppingnum) VALUES(#{userId},#{productId},#{quantity}) "
            + "ON DUPLICATE KEY UPDATE shoppingnum=shoppingnum+VALUES(shoppingnum)")
    int addCart(@Param("userId") long userId, @Param("productId") long productId, @Param("quantity") int quantity);

    @Select("SELECT c.id AS cartid,c.shoppingnum,g.id AS productid,g.gname,"
            + "COALESCE(fs.flash_price,g.grprice) AS grprice,g.gstore,g.gpicture AS picture,"
            + "(c.shoppingnum*COALESCE(fs.flash_price,g.grprice)) AS linetotal "
            + "FROM cart c JOIN goods g ON g.id=c.goodstable_id "
            + "LEFT JOIN flash_sale fs ON fs.goodstable_id=g.id "
            + "WHERE c.busertable_id=#{userId} ORDER BY c.id DESC")
    List<Map<String, Object>> cartRows(@Param("userId") long userId);

    @Select("SELECT c.id,c.shoppingnum,g.gstore FROM cart c JOIN goods g ON g.id=c.goodstable_id "
            + "WHERE c.busertable_id=#{userId} AND c.goodstable_id=#{productId}")
    Map<String, Object> cartItem(@Param("userId") long userId, @Param("productId") long productId);

    @Update("UPDATE cart SET shoppingnum=#{quantity} WHERE id=#{cartId} AND busertable_id=#{userId}")
    int updateCartQuantity(@Param("cartId") long cartId, @Param("userId") long userId, @Param("quantity") int quantity);

    @Delete("DELETE FROM cart WHERE id=#{cartId} AND busertable_id=#{userId}")
    int deleteCartItem(@Param("cartId") long cartId, @Param("userId") long userId);

    @Delete("DELETE FROM cart WHERE busertable_id=#{userId}")
    int clearCart(@Param("userId") long userId);

    @Insert("INSERT IGNORE INTO focus(goodstable_id,busertable_id) VALUES(#{productId},#{userId})")
    int addFavorite(@Param("userId") long userId, @Param("productId") long productId);

    @Delete("DELETE FROM focus WHERE busertable_id=#{userId} AND goodstable_id=#{productId}")
    int removeFavorite(@Param("userId") long userId, @Param("productId") long productId);

    @Select("SELECT g.id,g.gname,g.grprice,g.goprice,g.gstore,g.gpicture AS picture,t.typename FROM focus f "
            + "JOIN goods g ON g.id=f.goodstable_id JOIN goodstype t ON t.id=g.goodstype_id "
            + "WHERE f.busertable_id=#{userId} ORDER BY f.focustime DESC")
    List<Map<String, Object>> favorites(@Param("userId") long userId);

    @Insert("INSERT INTO orderbase(busertable_id,amount,status) VALUES(#{userId},#{amount},0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrder(Map<String, Object> order);

    @Insert("INSERT INTO orderdetail(orderbasetable_id,goodstable_id,shoppingnum,unit_price) "
            + "VALUES(#{orderId},#{productId},#{quantity},#{unitPrice})")
    int insertOrderDetail(@Param("orderId") long orderId, @Param("productId") long productId,
                          @Param("quantity") int quantity, @Param("unitPrice") Object unitPrice);

    @Update("UPDATE goods SET gstore=gstore-#{quantity} WHERE id=#{productId} AND gstore >= #{quantity}")
    int reduceStock(@Param("productId") long productId, @Param("quantity") int quantity);

    @Select("SELECT ob.id,ob.amount,ob.status,ob.orderdate FROM orderbase ob "
            + "WHERE ob.busertable_id=#{userId} ORDER BY ob.orderdate DESC LIMIT #{size} OFFSET #{offset}")
    List<Map<String, Object>> userOrders(@Param("userId") long userId, @Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM orderbase WHERE busertable_id=#{userId}")
    int countUserOrders(@Param("userId") long userId);

    @Select("SELECT ob.id,ob.amount,ob.status,ob.orderdate FROM orderbase ob "
            + "WHERE ob.id=#{orderId} AND ob.busertable_id=#{userId}")
    Map<String, Object> userOrder(@Param("orderId") long orderId, @Param("userId") long userId);

    @Select("SELECT od.shoppingnum,od.unit_price AS unitprice,g.id AS productid,g.gname,g.gpicture "
            + "FROM orderdetail od JOIN goods g ON g.id=od.goodstable_id WHERE od.orderbasetable_id=#{orderId}")
    List<Map<String, Object>> orderDetails(@Param("orderId") long orderId);

    @Update("UPDATE orderbase SET status=1 WHERE id=#{orderId} AND busertable_id=#{userId} AND status=0")
    int markOrderPaid(@Param("orderId") long orderId, @Param("userId") long userId);

    @Select("SELECT ob.id,ob.amount,ob.status,ob.orderdate,u.bemail FROM orderbase ob "
            + "JOIN busertable u ON u.id=ob.busertable_id ORDER BY ob.orderdate DESC LIMIT #{size} OFFSET #{offset}")
    List<Map<String, Object>> allOrders(@Param("offset") int offset, @Param("size") int size);

    @Select("SELECT ob.id,ob.amount,ob.status,ob.orderdate,u.bemail FROM orderbase ob "
            + "JOIN busertable u ON u.id=ob.busertable_id WHERE ob.id=#{id}")
    Map<String, Object> adminOrder(@Param("id") long id);

    @Select("SELECT COUNT(*) FROM orderbase")
    int countAllOrders();

    @Select("SELECT COALESCE(SUM(amount),0) FROM orderbase WHERE status=1")
    Object totalSales();

    @Select("SELECT COUNT(*) FROM busertable")
    int countUsers();

    @Select("SELECT COUNT(*) FROM goods")
    int countAllProducts();

    @Select("SELECT CONCAT(YEAR(orderdate),'-',LPAD(MONTH(orderdate),2,'0')) AS salemonth,COALESCE(SUM(amount),0) AS sales "
            + "FROM orderbase WHERE status=1 AND orderdate >= TIMESTAMPADD(MONTH,-11,CURRENT_DATE) "
            + "GROUP BY CONCAT(YEAR(orderdate),'-',LPAD(MONTH(orderdate),2,'0')) ORDER BY salemonth")
    List<Map<String, Object>> monthlySales();

    @Select("SELECT t.typename,COALESCE(SUM(CASE WHEN ob.id IS NOT NULL THEN od.shoppingnum*od.unit_price ELSE 0 END),0) AS sales "
            + "FROM goodstype t LEFT JOIN goods g ON g.goodstype_id=t.id "
            + "LEFT JOIN orderdetail od ON od.goodstable_id=g.id "
            + "LEFT JOIN orderbase ob ON ob.id=od.orderbasetable_id AND ob.status=1 "
            + "GROUP BY t.id,t.typename ORDER BY sales DESC")
    List<Map<String, Object>> categorySales();

    @Select("SELECT COUNT(*) FROM orderdetail WHERE goodstable_id=#{id}")
    int countOrderDetailsForProduct(@Param("id") long id);

    /* ---------- 购买记录与评价 ---------- */

    @Select("SELECT g.id, g.gname, g.gpicture AS picture, g.grprice, t.typename, "
            + "COUNT(DISTINCT ob.id) AS purchasecount, MAX(ob.orderdate) AS lastordered, "
            + "MAX(pr.rating) AS rating, MAX(pr.content) AS reviewcontent, MAX(pr.updated_at) AS reviewedat "
            + "FROM orderdetail od JOIN orderbase ob ON ob.id=od.orderbasetable_id AND ob.status=1 "
            + "JOIN goods g ON g.id=od.goodstable_id JOIN goodstype t ON t.id=g.goodstype_id "
            + "LEFT JOIN product_review pr ON pr.goodstable_id=g.id AND pr.busertable_id=ob.busertable_id "
            + "WHERE ob.busertable_id=#{userId} GROUP BY g.id,g.gname,g.gpicture,g.grprice,t.typename "
            + "ORDER BY lastordered DESC, g.id DESC")
    List<Map<String, Object>> purchasedProducts(@Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM orderdetail od JOIN orderbase ob ON ob.id=od.orderbasetable_id "
            + "WHERE ob.busertable_id=#{userId} AND ob.status=1 AND od.goodstable_id=#{productId}")
    int countPaidPurchase(@Param("userId") long userId, @Param("productId") long productId);

    @Insert("INSERT INTO product_review(busertable_id,goodstable_id,rating,content,created_at,updated_at) "
            + "VALUES(#{userId},#{productId},#{rating},#{content},CURRENT_TIMESTAMP,CURRENT_TIMESTAMP) "
            + "ON DUPLICATE KEY UPDATE rating=#{rating},content=#{content},updated_at=CURRENT_TIMESTAMP")
    int saveReview(@Param("userId") long userId, @Param("productId") long productId,
                   @Param("rating") int rating, @Param("content") String content);

    @Select("SELECT COUNT(*) AS reviewcount, COALESCE(AVG(rating),0) AS avgrating "
            + "FROM product_review WHERE goodstable_id=#{productId}")
    Map<String, Object> productReviewSummary(@Param("productId") long productId);

    @Select("SELECT r.rating, r.content, r.created_at AS createdat, "
            + "CONCAT(SUBSTRING(u.bemail,1,2),'***') AS reviewer "
            + "FROM product_review r JOIN busertable u ON u.id=r.busertable_id "
            + "WHERE r.goodstable_id=#{productId} ORDER BY r.updated_at DESC, r.id DESC LIMIT #{limit}")
    List<Map<String, Object>> productReviews(@Param("productId") long productId, @Param("limit") int limit);

    /* ---------- 智能客服对话 ---------- */

    @Insert("INSERT INTO chat_message(session_key,busertable_id,sender,content,created_at) "
            + "VALUES(#{sessionKey},#{userId},#{sender},#{content},CURRENT_TIMESTAMP)")
    int insertChatMessage(@Param("sessionKey") String sessionKey, @Param("userId") Long userId,
                          @Param("sender") String sender, @Param("content") String content);

    @Select("SELECT sender, content, created_at AS createdat FROM chat_message "
            + "WHERE session_key=#{sessionKey} ORDER BY id")
    List<Map<String, Object>> chatMessages(@Param("sessionKey") String sessionKey);

    @Select("SELECT cm.session_key AS sessionkey, COALESCE(MAX(u.bemail),'游客') AS bemail, "
            + "COUNT(*) AS messagecount, MAX(cm.created_at) AS lastmessageat "
            + "FROM chat_message cm LEFT JOIN busertable u ON u.id=cm.busertable_id "
            + "GROUP BY cm.session_key ORDER BY lastmessageat DESC")
    List<Map<String, Object>> chatConversations();

    @Select("SELECT COALESCE(MAX(u.bemail),'游客') FROM chat_message cm "
            + "LEFT JOIN busertable u ON u.id=cm.busertable_id WHERE cm.session_key=#{sessionKey}")
    String chatOwner(@Param("sessionKey") String sessionKey);

    /* ---------- 场景组合购 ---------- */

    @Select("SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, "
            + "g.goodstype_id AS categoryid, t.typename, COALESCE(pc.click_count,0) AS clicks, "
            + "COALESCE(rs.avgrating,0) AS avgrating, COALESCE(rs.reviewcount,0) AS reviewcount "
            + "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id "
            + "LEFT JOIN product_click pc ON pc.goodstable_id=g.id "
            + "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id "
            + "WHERE g.gname=#{name} AND NOT EXISTS (SELECT 1 FROM flash_sale fs2 WHERE fs2.goodstable_id=g.id) LIMIT 1")
    Map<String, Object> productByName(@Param("name") String name);

    /* ---------- 限时秒杀 ---------- */

    @Select("SELECT fs.id, fs.goodstable_id AS productid, fs.flash_price AS flashprice, fs.sale_time AS saletime, "
            + "g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, t.typename, "
            + "COALESCE(pc.click_count,0) AS clicks, COALESCE(rs.avgrating,0) AS avgrating, "
            + "COALESCE(rs.reviewcount,0) AS reviewcount "
            + "FROM flash_sale fs JOIN goods g ON g.id=fs.goodstable_id "
            + "JOIN goodstype t ON t.id=g.goodstype_id "
            + "LEFT JOIN product_click pc ON pc.goodstable_id=g.id "
            + "LEFT JOIN (SELECT goodstable_id, AVG(rating) AS avgrating, COUNT(*) AS reviewcount "
            + "FROM product_review GROUP BY goodstable_id) rs ON rs.goodstable_id=g.id "
            + "ORDER BY fs.id DESC LIMIT 1")
    Map<String, Object> activeFlashSale();

    @Select("SELECT g.id, g.gname, g.grprice, g.gstore, t.typename FROM goods g "
            + "JOIN goodstype t ON t.id=g.goodstype_id ORDER BY g.id DESC")
    List<Map<String, Object>> flashSaleCandidates();

    @Insert("INSERT INTO flash_sale(goodstable_id,flash_price,sale_time,created_at) "
            + "VALUES(#{productId},#{flashPrice},#{saleTime},CURRENT_TIMESTAMP)")
    int insertFlashSale(@Param("productId") long productId, @Param("flashPrice") BigDecimal flashPrice,
                        @Param("saleTime") Timestamp saleTime);

    @Delete("DELETE FROM flash_sale")
    int clearFlashSale();
}
