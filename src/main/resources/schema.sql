CREATE TABLE IF NOT EXISTS admin (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    aname VARCHAR(50) NOT NULL UNIQUE,
    apwd VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS busertable (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    bemail VARCHAR(100) NOT NULL UNIQUE,
    bpwd VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS goodstype (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    typename VARCHAR(50) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS goods (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    gname VARCHAR(100) NOT NULL,
    goprice DECIMAL(10,2) NOT NULL,
    grprice DECIMAL(10,2) NOT NULL,
    gstore INT NOT NULL DEFAULT 0,
    gpicture VARCHAR(255),
    isshow TINYINT NOT NULL DEFAULT 0,
    goodstype_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_goods_type FOREIGN KEY (goodstype_id) REFERENCES goodstype(id),
    INDEX idx_goods_type (goodstype_id),
    INDEX idx_goods_ad (isshow)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cart (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    busertable_id BIGINT NOT NULL,
    goodstable_id BIGINT NOT NULL,
    shoppingnum INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_cart_user FOREIGN KEY (busertable_id) REFERENCES busertable(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE,
    UNIQUE KEY uk_cart_user_goods (busertable_id, goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS focus (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    goodstable_id BIGINT NOT NULL,
    busertable_id BIGINT NOT NULL,
    focustime TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_focus_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE,
    CONSTRAINT fk_focus_user FOREIGN KEY (busertable_id) REFERENCES busertable(id) ON DELETE CASCADE,
    UNIQUE KEY uk_focus_user_goods (busertable_id, goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS orderbase (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    busertable_id BIGINT NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0待支付，1已支付',
    orderdate TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_user FOREIGN KEY (busertable_id) REFERENCES busertable(id),
    INDEX idx_order_user_date (busertable_id, orderdate),
    INDEX idx_order_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS orderdetail (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    orderbasetable_id BIGINT NOT NULL,
    goodstable_id BIGINT NOT NULL,
    shoppingnum INT NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_detail_order FOREIGN KEY (orderbasetable_id) REFERENCES orderbase(id) ON DELETE CASCADE,
    CONSTRAINT fk_detail_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id),
    INDEX idx_detail_goods (goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS product_click (
    goodstable_id BIGINT PRIMARY KEY,
    click_count INT NOT NULL DEFAULT 0,
    last_clicked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_click_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_product_click (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    busertable_id BIGINT NOT NULL,
    goodstable_id BIGINT NOT NULL,
    click_count INT NOT NULL DEFAULT 0,
    last_clicked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_click_user FOREIGN KEY (busertable_id) REFERENCES busertable(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_click_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE,
    UNIQUE KEY uk_user_product_click (busertable_id, goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS product_review (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    busertable_id BIGINT NOT NULL,
    goodstable_id BIGINT NOT NULL,
    rating TINYINT NOT NULL,
    content VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_review_user FOREIGN KEY (busertable_id) REFERENCES busertable(id) ON DELETE CASCADE,
    CONSTRAINT fk_review_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE,
    UNIQUE KEY uk_review_user_goods (busertable_id, goodstable_id),
    INDEX idx_review_goods (goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS chat_message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    session_key VARCHAR(100) NOT NULL,
    busertable_id BIGINT,
    sender VARCHAR(20) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chat_user FOREIGN KEY (busertable_id) REFERENCES busertable(id) ON DELETE SET NULL,
    INDEX idx_chat_session (session_key, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS flash_sale (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    goodstable_id BIGINT NOT NULL,
    flash_price DECIMAL(10,2) NOT NULL,
    sale_time TIMESTAMP(3) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_flash_goods FOREIGN KEY (goodstable_id) REFERENCES goods(id) ON DELETE CASCADE,
    UNIQUE KEY uk_flash_goods (goodstable_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
