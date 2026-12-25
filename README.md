# 简选商城（Spring Boot + Thymeleaf + MyBatis + MySQL）

这是一个适合课程演示的简单电商项目。前台包含商品浏览、搜索、分类、详情、注册登录、验证码、购物车、收藏、下单、模拟支付、订单查看和修改密码；后台包含管理员登录、商品与分类管理、订单查询和销售统计。项目还增加了基于商品数据的智能客服、限时秒杀、购买记录和已购商品评价。

界面采用常见开源商城首页的商品卡片、分类栏和简洁导航布局，并使用项目本地 CSS 实现，不依赖在线组件库。布局参考 [Start Bootstrap Shop Homepage](https://startbootstrap.com/template/shop-homepage)（MIT License）。

## 第一次运行

1. 安装 JDK 17 或更高版本，并在 IntelliJ IDEA 中以 Maven 项目打开本目录。
2. 确认 MySQL 服务正在运行。你已经连接好的数据库服务器是 localhost:3306，数据库用户名是 root。
3. 在 IDEA 的 Database 控制台或 MySQL 命令行执行 database/create_database.sql。这个脚本只创建 ecommerce_platform 数据库，不会删除已有数据。
4. 在 IDEA 打开 DemoApplication.java 并运行。第一次启动时，Spring Boot 会自动执行 src/main/resources/schema.sql 创建 13 张表，并插入初始管理员、商品分类和几件演示商品。已有数据库会补建客服、秒杀、评价和浏览记录相关的新表，不会清空已有数据。
5. 打开 http://localhost:8080。用户可以先注册一个邮箱，再体验购物流程。

### 配置 MySQL 密码

密码没有写入项目文件。打开 IDEA 的“运行/调试配置”，选择 DemoApplication，在“环境变量”中加入（把右边替换为你电脑上的真实密码）：

    DB_PASSWORD=你的MySQL密码

如果数据库用户名不是 root，再增加 DB_USERNAME=你的用户名。默认连接地址已经是 localhost:3306/ecommerce_platform；其他地址可以通过 DB_URL 覆盖。也可以在操作系统环境变量中配置这些值。

### 配置 DeepSeek 智能客服

项目根目录的 `.env.example` 是配置示例。创建本地 `.env` 文件并填写 `DEEPSEEK_API_KEY=你的密钥`，也可以在 IDEA 运行配置的环境变量中设置 `DEEPSEEK_API_KEY`。`.env` 已加入 Git 忽略规则，不会上传到仓库。Base URL 默认是 `https://api.deepseek.com`，模型默认是 `deepseek-flash`；未配置密钥或 API 暂时不可用时，客服会使用内置商品问答作为备用回答。

登录用户可以在客服中发送“帮我下单 商品完整名称 2件”。系统会根据真实在售商品、库存和秒杀价创建待支付订单，然后打开订单详情页；用户核对金额后点击“模拟支付”完成演示流程。游客触发支付时会先登录，登录后返回原订单页面。

第一次启动管理员账号为 admin，密码为 admin123，入口在首页页脚“管理员入口”。请仅用于本地课程演示，准备长期使用时应修改默认密码。

## 页面地址

- 商城首页：/
- 用户注册、登录：/register、/login
- 购物车、收藏、订单、账户：/cart、/favorites、/orders、/account
- 智能客服、创新功能说明、购买记录：/chat、/innovation、/purchases
- 管理后台：/admin
- 管理员登录：/admin/login
- 管理秒杀和客服对话：/admin/flash-sale、/admin/chat

## 数据表

数据库脚本建立 admin、busertable、goodstype、goods、cart、focus、orderbase、orderdetail、product_click、user_product_click、product_review、chat_message 和 flash_sale 共 13 张表。外键和唯一索引保证分类、购物车、收藏、评价和订单之间的基本一致性。订单明细额外保存下单时单价，避免商品改价后历史订单金额跟着变化。

schema.sql 使用 CREATE TABLE IF NOT EXISTS，重复启动不会清空数据。首次运行会生成演示商品；后续启动不会重复插入。上传图片保存在项目根目录 uploads 下，并通过 /uploads/... 访问。

## 演示流程

1. 注册一个用户并登录。
2. 首页按分类浏览或搜索商品，打开商品详情。
3. 收藏商品，或加入购物车并修改数量。
4. 提交订单，在订单详情页点击“模拟支付”。这不会产生真实扣款。
5. 打开管理员入口，用初始管理员账号登录，维护商品/分类并查看订单和销售统计。
6. 在“创新功能说明”页面体验智能客服、秒杀和评价；登录后可以查看购买记录并评价已支付订单中的商品。
7. 管理员可以在“限时秒杀”页面设置活动，在“客服对话”页面查看顾客和智能客服的聊天记录。

项目默认使用 8080 端口。如果端口被本项目的旧运行进程占用，先在 IDEA 的运行窗口点击停止，再重新启动；如果 8080 正被其他程序使用，可在 IDEA 运行配置中设置 SERVER_PORT=8081。

## 目录提示

- database/create_database.sql：创建数据库。
- src/main/resources/schema.sql：自动创建表结构。
- src/main/java/com/example/demo/shop/ShopMapper.java：MyBatis SQL。
- src/main/java/com/example/demo/shop/ShopService.java：注册、购物车、下单和密码修改业务。
- src/main/java/com/example/demo/shop/ChatService.java：读取商品数据并回答常见咨询。
- src/main/java/com/example/demo/shop/FlashSaleService.java：管理员秒杀活动管理。
- src/main/resources/templates/shop：商城前台页面。
- src/main/resources/templates/admin：管理后台页面。
- src/main/resources/static/css/shop.css：页面样式。
