CREATE DATABASE IF NOT EXISTS huangshan_tourism CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE huangshan_tourism;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    email VARCHAR(100),
    role VARCHAR(20) DEFAULT 'USER',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS attractions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    image_url VARCHAR(255),
    price DECIMAL(10, 2),
    opening_hours VARCHAR(100),
    category VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS routes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    duration VARCHAR(50),
    price DECIMAL(10, 2),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS comments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    attraction_id BIGINT,
    content TEXT,
    rating INT,
    status VARCHAR(20) DEFAULT 'PENDING',
    tags VARCHAR(255),
    official_reply TEXT,
    official_replied_at TIMESTAMP NULL,
    order_id VARCHAR(64),
    sensitive_hit TINYINT(1) DEFAULT 0,
    handle_status VARCHAR(20),
    handler VARCHAR(50),
    handle_note VARCHAR(500),
    handled_at TIMESTAMP NULL,
    featured TINYINT(1) DEFAULT 0,
    featured_weight INT DEFAULT 100,
    featured_position VARCHAR(30),
    helpful_count INT DEFAULT 0,
    points_awarded INT DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (attraction_id) REFERENCES attractions(id)
);

CREATE TABLE IF NOT EXISTS weekly_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    week_start DATE NOT NULL,
    week_end DATE NOT NULL,
    week_label VARCHAR(20),
    review_count INT DEFAULT 0,
    avg_rating DOUBLE,
    prev_avg_rating DOUBLE,
    new_reports INT DEFAULT 0,
    sensitive_hits INT DEFAULT 0,
    negative_count INT DEFAULT 0,
    negative_closed INT DEFAULT 0,
    close_rate DOUBLE,
    summary TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_week_start (week_start)
);

CREATE TABLE IF NOT EXISTS review_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    reporter_id BIGINT,
    reporter_name VARCHAR(50),
    reason VARCHAR(255),
    status VARCHAR(20) DEFAULT 'PENDING',
    handle_note VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    handled_at TIMESTAMP NULL,
    FOREIGN KEY (review_id) REFERENCES comments(id)
);

CREATE TABLE IF NOT EXISTS sensitive_words (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    word VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reply_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT IGNORE INTO sensitive_words (word) VALUES ('垃圾'), ('骗子'), ('假货'), ('差评托'), ('辱骂');
INSERT IGNORE INTO reply_templates (title, content) VALUES
('感谢好评', '感谢您的好评与支持！我们会继续努力，为您提供更优质的游览体验。'),
('致歉与改进', '非常抱歉给您带来不佳体验，您反馈的问题我们已记录并将尽快整改，期待再次为您服务。'),
('欢迎再来', '感谢您的到访，期待您再次光临黄山，祝您生活愉快！');

CREATE TABLE IF NOT EXISTS reputation_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attraction_id BIGINT NOT NULL,
    attraction_name VARCHAR(100),
    title VARCHAR(200) NOT NULL,
    description TEXT,
    target_avg_rating DOUBLE,
    target_positive_rate DOUBLE,
    deadline DATE,
    owner VARCHAR(50),
    status VARCHAR(20) DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    target_role VARCHAR(20),
    title VARCHAR(100) NOT NULL,
    content TEXT,
    type VARCHAR(30),
    is_read TINYINT(1) DEFAULT 0,
    related_id BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS point_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    review_id BIGINT,
    points INT NOT NULL,
    reason VARCHAR(100),
    type VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    item_id BIGINT,
    item_type VARCHAR(20), -- 'ATTRACTION', 'ROUTE', 'HOTEL'
    booking_date DATE,
    status VARCHAR(20), -- 'PENDING', 'CONFIRMED', 'CANCELLED'
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

-- Seed Data
INSERT INTO users (username, password, email, role) VALUES ('admin', '123456', 'admin@example.com', 'ADMIN');
INSERT INTO users (username, password, email, role) VALUES ('user', '123456', 'user@example.com', 'USER');

INSERT INTO attractions (name, description, image_url, price, opening_hours, category) VALUES 
('迎客松', '黄山标志性景观，树龄至少已有800年，黄山“四绝”之一。', 'https://images.unsplash.com/photo-1505765050516-f72dcac9c60e?ixlib=rb-1.2.1&auto=format&fit=crop&w=1350&q=80', 0.00, '全天', '黄山风景区'),
('光明顶', '黄山第二高峰，海拔1860米，是看日出、观云海的最佳地点之一。', 'https://images.unsplash.com/photo-1506748686214-e9df14d4d9d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=1350&q=80', 0.00, '全天', '黄山风景区'),
('飞来石', '重约360吨，形态奇特，似从天外飞来，又名“飞来峰”。', 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?q=80&w=2074&auto=format&fit=crop', 0.00, '全天', '黄山风景区');

INSERT INTO routes (name, description, duration, price) VALUES 
('黄山一日游精华线', '包含迎客松、光明顶、飞来石等核心景点。', '1天', 190.00),
('黄山二日游深度线', '深度游览黄山全景，包含住宿一晚。', '2天', 580.00);
