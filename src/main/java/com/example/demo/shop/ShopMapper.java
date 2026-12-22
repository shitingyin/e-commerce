package com.example.demo.shop;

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
            "SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryId, t.typename",
            "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id",
            "<where>",
            "<if test='q != null and q != \"\"'> AND g.gname LIKE CONCAT('%', #{q}, '%') </if>",
            "<if test='categoryId != null'> AND g.goodstype_id=#{categoryId} </if>",
            "<if test='availableOnly'> AND g.gstore &gt; 0 </if>",
            "</where> ORDER BY g.id DESC LIMIT #{size} OFFSET #{offset}",
            "</script>"})
    List<Map<String, Object>> products(@Param("q") String q,
                                       @Param("categoryId") Long categoryId,
                                       @Param("availableOnly") boolean availableOnly,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    @Select({"<script>", "SELECT COUNT(*) FROM goods g",
            "<where>",
            "<if test='q != null and q != \"\"'> AND g.gname LIKE CONCAT('%', #{q}, '%') </if>",
            "<if test='categoryId != null'> AND g.goodstype_id=#{categoryId} </if>",
            "<if test='availableOnly'> AND g.gstore &gt; 0 </if>",
            "</where>", "</script>"})
    int countProducts(@Param("q") String q,
                      @Param("categoryId") Long categoryId,
                      @Param("availableOnly") boolean availableOnly);

    @Select("SELECT g.id,g.gname,g.grprice,g.gpicture AS picture,g.isshow FROM goods g "
            + "WHERE g.isshow=1 AND g.gstore>0 ORDER BY g.id DESC LIMIT 4")
    List<Map<String, Object>> featuredProducts();

    @Select("SELECT g.id, g.gname, g.goprice, g.grprice, g.gstore, g.gpicture AS picture, g.isshow, g.goodstype_id AS categoryId, t.typename "
            + "FROM goods g JOIN goodstype t ON t.id=g.goodstype_id WHERE g.id=#{id}")
    Map<String, Object> product(@Param("id") long id);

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

    @Select("SELECT id,gname,grprice,gstore,gpicture FROM goods WHERE id=#{id}")
    Map<String, Object> productForCart(@Param("id") long id);

    @Insert("INSERT INTO cart(busertable_id,goodstable_id,shoppingnum) VALUES(#{userId},#{productId},#{quantity}) "
            + "ON DUPLICATE KEY UPDATE shoppingnum=shoppingnum+VALUES(shoppingnum)")
    int addCart(@Param("userId") long userId, @Param("productId") long productId, @Param("quantity") int quantity);

    @Select("SELECT c.id AS cartId,c.shoppingnum,g.id AS productId,g.gname,g.grprice,g.gstore,g.gpicture AS picture,"
            + "(c.shoppingnum*g.grprice) AS lineTotal FROM cart c JOIN goods g ON g.id=c.goodstable_id "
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

    @Select("SELECT od.shoppingnum,od.unit_price AS unitPrice,g.id AS productId,g.gname,g.gpicture "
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

    @Select("SELECT DATE_FORMAT(orderdate,'%Y-%m') AS month,COALESCE(SUM(amount),0) AS sales "
            + "FROM orderbase WHERE status=1 AND orderdate >= DATE_SUB(CURDATE(),INTERVAL 11 MONTH) "
            + "GROUP BY DATE_FORMAT(orderdate,'%Y-%m') ORDER BY month")
    List<Map<String, Object>> monthlySales();

    @Select("SELECT t.typename,COALESCE(SUM(CASE WHEN ob.id IS NOT NULL THEN od.shoppingnum*od.unit_price ELSE 0 END),0) AS sales "
            + "FROM goodstype t LEFT JOIN goods g ON g.goodstype_id=t.id "
            + "LEFT JOIN orderdetail od ON od.goodstable_id=g.id "
            + "LEFT JOIN orderbase ob ON ob.id=od.orderbasetable_id AND ob.status=1 "
            + "GROUP BY t.id,t.typename ORDER BY sales DESC")
    List<Map<String, Object>> categorySales();

    @Select("SELECT COUNT(*) FROM orderdetail WHERE goodstable_id=#{id}")
    int countOrderDetailsForProduct(@Param("id") long id);
}
