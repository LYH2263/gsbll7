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
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (attraction_id) REFERENCES attractions(id)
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

-- 景点评价运营中台相关表
CREATE TABLE IF NOT EXISTS reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attraction_id BIGINT NOT NULL,
    attraction_name VARCHAR(100),
    attraction_image VARCHAR(500),
    user_id BIGINT,
    username VARCHAR(64) NOT NULL,
    user_avatar VARCHAR(500),
    order_no VARCHAR(64),
    rating INT NOT NULL,
    content TEXT,
    tags VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    hidden_reason VARCHAR(255),
    sensitive_hit TINYINT(1) DEFAULT 0,
    matched_words VARCHAR(255),
    closure_status VARCHAR(20),
    assignee VARCHAR(64),
    closure_remark VARCHAR(500),
    closed_at TIMESTAMP NULL,
    is_featured TINYINT(1) DEFAULT 0,
    feature_weight INT DEFAULT 0,
    feature_position VARCHAR(50),
    featured_at TIMESTAMP NULL,
    helpful_count INT DEFAULT 0,
    quality_score DOUBLE DEFAULT 0,
    points_awarded TINYINT(1) DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_review_attraction (attraction_id),
    INDEX idx_review_status (status),
    INDEX idx_review_user (username)
);

CREATE TABLE IF NOT EXISTS review_replies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    admin VARCHAR(64) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_reply_review (review_id)
);

CREATE TABLE IF NOT EXISTS review_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    reporter VARCHAR(64),
    reason VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    handled_by VARCHAR(64),
    handle_remark VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    handled_at TIMESTAMP NULL,
    INDEX idx_report_status (status)
);

CREATE TABLE IF NOT EXISTS reply_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    category VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sensitive_words (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    word VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS review_helpful_votes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    review_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_vote (review_id, username)
);

CREATE TABLE IF NOT EXISTS review_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attraction_id BIGINT NOT NULL,
    attraction_name VARCHAR(100),
    title VARCHAR(100) NOT NULL,
    description TEXT,
    target_avg DOUBLE,
    target_good_rate DOUBLE,
    due_date DATE,
    assignee VARCHAR(64),
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient VARCHAR(64) NOT NULL,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(200) NOT NULL,
    content TEXT,
    ref_id BIGINT,
    is_read TINYINT(1) DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notif_recipient (recipient, is_read)
);

CREATE TABLE IF NOT EXISTS point_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    points INT NOT NULL,
    source VARCHAR(30) NOT NULL,
    review_id BIGINT,
    remark VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_point_user (username)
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

INSERT INTO reply_templates (title, content, category) VALUES
('感谢好评', '亲爱的游客，非常感谢您对黄山景区的认可与好评！我们将继续努力，为您提供更优质的游览体验。期待您的再次光临！', '好评回复'),
('致歉与改进', '非常抱歉给您带来了不佳的体验。我们已将您反馈的问题记录并转交相关部门整改，欢迎您随时通过客服与我们联系。', '差评回复'),
('通用感谢', '感谢您的宝贵评价，您的建议是我们持续进步的动力。黄山旅游平台竭诚为您服务！', '通用');

INSERT INTO sensitive_words (word) VALUES ('垃圾'), ('骗子'), ('脏话示例');
