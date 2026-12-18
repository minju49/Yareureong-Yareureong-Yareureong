-- 기말과제 전용 빈 DB에서 사용한다. 기존 학교 DB의 테이블을 변경하지 않는다.
CREATE TABLE IF NOT EXISTS cafe_admin (
    login_id VARCHAR(40) PRIMARY KEY,
    salt CHAR(32) NOT NULL,
    pass_hash CHAR(64) NOT NULL
);
CREATE TABLE IF NOT EXISTS menus_catalog (
    id INT PRIMARY KEY,
    menu_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL UNIQUE,
    category VARCHAR(20) NOT NULL,
    price INT NOT NULL CHECK (price BETWEEN 1 AND 1000000),
    temperatures VARCHAR(16) NOT NULL,
    sold_out BOOLEAN NOT NULL DEFAULT FALSE,
    revision INT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS cafe_option_catalog (
    option_id VARCHAR(32) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    price INT NOT NULL CHECK(price >= 0)
);
CREATE TABLE IF NOT EXISTS cafe_menu_options (
    menu_id VARCHAR(64) PRIMARY KEY,
    allow_shot BOOLEAN NOT NULL,
    allow_whip BOOLEAN NOT NULL,
    default_whipped BOOLEAN NOT NULL,
    FOREIGN KEY (menu_id) REFERENCES menus_catalog(menu_id)
);
CREATE TABLE IF NOT EXISTS cafe_orders (
    order_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id CHAR(36) NOT NULL UNIQUE,
    request_hash CHAR(64) NOT NULL,
    service_type VARCHAR(16) NOT NULL,
    total_price INT NOT NULL CHECK(total_price > 0),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS cafe_order_items (
    order_id BIGINT NOT NULL,
    line_no INT NOT NULL,
    menu_id VARCHAR(64) NOT NULL,
    menu_name VARCHAR(100) NOT NULL,
    unit_price INT NOT NULL,
    quantity INT NOT NULL CHECK(quantity BETWEEN 1 AND 99),
    temperature VARCHAR(8) NOT NULL,
    extra_shots INT NOT NULL,
    whipped_cream VARCHAR(16) NOT NULL,
    option_unit_price INT NOT NULL,
    PRIMARY KEY (order_id,line_no),
    FOREIGN KEY (order_id) REFERENCES cafe_orders(order_id),
    FOREIGN KEY (menu_id) REFERENCES menus_catalog(menu_id)
);
