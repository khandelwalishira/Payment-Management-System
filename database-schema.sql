-- =====================================================
-- Payments Application Database Schema
-- AWS RDS PostgreSQL Database
-- =====================================================

-- Create Database (run this separately as superuser)
-- CREATE DATABASE payments_db;

-- =====================================================
-- ACCOUNTS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS accounts (
    id BIGSERIAL PRIMARY KEY,
    account_holder VARCHAR(100) NOT NULL UNIQUE,
    account_number VARCHAR(30) NOT NULL UNIQUE,
    bank_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for accounts table
CREATE INDEX IF NOT EXISTS idx_account_number ON accounts(account_number);
CREATE INDEX IF NOT EXISTS idx_email ON accounts(email);
CREATE INDEX IF NOT EXISTS idx_account_holder ON accounts(account_holder);
CREATE INDEX IF NOT EXISTS idx_status ON accounts(account_status);

-- =====================================================
-- PAYMENTS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS payments (
    id BIGSERIAL PRIMARY KEY,
    sender VARCHAR(100) NOT NULL,
    receiver VARCHAR(100) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    gateway_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    transaction_id VARCHAR(100) UNIQUE,
    reference_number VARCHAR(100) UNIQUE,
    error_message TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    retry_count INT DEFAULT 0
);

-- Create indexes for payments table
CREATE INDEX IF NOT EXISTS idx_sender ON payments(sender);
CREATE INDEX IF NOT EXISTS idx_receiver ON payments(receiver);
CREATE INDEX IF NOT EXISTS idx_status ON payments(status);
CREATE INDEX IF NOT EXISTS idx_gateway_type ON payments(gateway_type);
CREATE INDEX IF NOT EXISTS idx_transaction_id ON payments(transaction_id);
CREATE INDEX IF NOT EXISTS idx_reference_number ON payments(reference_number);
CREATE INDEX IF NOT EXISTS idx_created_at ON payments(created_at);
CREATE INDEX IF NOT EXISTS idx_completed_at ON payments(completed_at);

-- Composite indexes for common queries
CREATE INDEX IF NOT EXISTS idx_sender_status ON payments(sender, status);
CREATE INDEX IF NOT EXISTS idx_receiver_status ON payments(receiver, status);
CREATE INDEX IF NOT EXISTS idx_gateway_status ON payments(gateway_type, status);
CREATE INDEX IF NOT EXISTS idx_created_completed ON payments(created_at, completed_at);

-- =====================================================
-- PAYMENT AUDIT TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS payment_audit (
    id BIGSERIAL PRIMARY KEY,
    payment_id BIGINT NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    details TEXT,
    response_code VARCHAR(10),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for payment_audit table
CREATE INDEX IF NOT EXISTS idx_payment_id ON payment_audit(payment_id);
CREATE INDEX IF NOT EXISTS idx_action ON payment_audit(action);
CREATE INDEX IF NOT EXISTS idx_audit_status ON payment_audit(status);
CREATE INDEX IF NOT EXISTS idx_audit_created_at ON payment_audit(created_at);
CREATE INDEX IF NOT EXISTS idx_payment_action ON payment_audit(payment_id, action);
CREATE INDEX IF NOT EXISTS idx_created_date ON payment_audit(created_at);

-- =====================================================
-- CREATE VIEWS FOR COMMON QUERIES
-- =====================================================

-- View for payment statistics
CREATE OR REPLACE VIEW v_payment_stats AS
SELECT 
    DATE(created_at) as transaction_date,
    gateway_type,
    status,
    COUNT(*) as total_transactions,
    SUM(amount) as total_amount,
    AVG(amount) as avg_amount,
    MIN(amount) as min_amount,
    MAX(amount) as max_amount
FROM payments
GROUP BY DATE(created_at), gateway_type, status;

-- View for account transaction summary
CREATE OR REPLACE VIEW v_account_transactions AS
SELECT 
    sender as account,
    COUNT(*) as total_sent,
    SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) as completed_sent,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_sent,
    SUM(CASE WHEN status = 'COMPLETED' THEN amount ELSE 0 END) as total_amount_sent
FROM payments
GROUP BY sender
UNION ALL
SELECT 
    receiver as account,
    COUNT(*) as total_received,
    SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) as completed_received,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_received,
    SUM(CASE WHEN status = 'COMPLETED' THEN amount ELSE 0 END) as total_amount_received
FROM payments
GROUP BY receiver;

-- =====================================================
-- SAMPLE DATA (Optional)
-- =====================================================

-- Insert sample accounts
INSERT INTO accounts (account_holder, account_number, bank_name, email, phone, balance, account_status)
VALUES 
    ('John Doe', '1234567890', 'State Bank of India', 'john@example.com', '9876543210', 50000.00, 'ACTIVE'),
    ('Jane Smith', '0987654321', 'HDFC Bank', 'jane@example.com', '9876543211', 75000.00, 'ACTIVE'),
    ('Bob Johnson', '1111111111', 'ICICI Bank', 'bob@example.com', '9876543212', 100000.00, 'ACTIVE')
ON CONFLICT DO NOTHING;

-- =====================================================
-- STORED PROCEDURES / FUNCTIONS (PostgreSQL)
-- =====================================================

-- Function to mark payment as completed
CREATE OR REPLACE FUNCTION sp_complete_payment(
    p_payment_id BIGINT,
    p_transaction_id VARCHAR(100)
)
RETURNS VOID AS $$
BEGIN
    UPDATE payments
    SET status = 'COMPLETED',
        transaction_id = p_transaction_id,
        completed_at = CURRENT_TIMESTAMP,
        updated_at = CURRENT_TIMESTAMP
    WHERE id = p_payment_id;
END;
$$ LANGUAGE plpgsql;

-- Function to mark payment as failed
CREATE OR REPLACE FUNCTION sp_fail_payment(
    p_payment_id BIGINT,
    p_error_message VARCHAR(500)
)
RETURNS VOID AS $$
BEGIN
    UPDATE payments
    SET status = 'FAILED',
        error_message = p_error_message,
        updated_at = CURRENT_TIMESTAMP
    WHERE id = p_payment_id;
END;
$$ LANGUAGE plpgsql;

-- =====================================================
-- TRIGGERS FOR AUTOMATIC TIMESTAMP UPDATES
-- =====================================================

-- Create trigger function for updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Trigger for payments table
DROP TRIGGER IF EXISTS update_payments_updated_at ON payments;
CREATE TRIGGER update_payments_updated_at
BEFORE UPDATE ON payments
FOR EACH ROW
EXECUTE FUNCTION update_updated_at_column();

-- Trigger for accounts table
DROP TRIGGER IF EXISTS update_accounts_updated_at ON accounts;
CREATE TRIGGER update_accounts_updated_at
BEFORE UPDATE ON accounts
FOR EACH ROW
EXECUTE FUNCTION update_updated_at_column();

-- =====================================================
-- GRANT PERMISSIONS (For PostgreSQL RDS User)
-- =====================================================
-- Run this with superuser credentials
-- CREATE USER app_user WITH PASSWORD 'secure_password';
-- GRANT CONNECT ON DATABASE payments_db TO app_user;
-- GRANT USAGE ON SCHEMA public TO app_user;
-- GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO app_user;
-- GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO app_user;
-- ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO app_user;
-- ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO app_user;

-- =====================================================
-- ACCOUNTS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_holder VARCHAR(100) NOT NULL UNIQUE,
    account_number VARCHAR(30) NOT NULL UNIQUE,
    bank_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_account_number (account_number),
    INDEX idx_email (email),
    INDEX idx_account_holder (account_holder),
    INDEX idx_status (account_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- PAYMENTS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sender VARCHAR(100) NOT NULL,
    receiver VARCHAR(100) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    gateway_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    transaction_id VARCHAR(100) UNIQUE,
    reference_number VARCHAR(100) UNIQUE,
    error_message LONGTEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    retry_count INT DEFAULT 0,
    INDEX idx_sender (sender),
    INDEX idx_receiver (receiver),
    INDEX idx_status (status),
    INDEX idx_gateway_type (gateway_type),
    INDEX idx_transaction_id (transaction_id),
    INDEX idx_reference_number (reference_number),
    INDEX idx_created_at (created_at),
    INDEX idx_completed_at (completed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- PAYMENT AUDIT TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS payment_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    details LONGTEXT,
    response_code VARCHAR(10),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE CASCADE,
    INDEX idx_payment_id (payment_id),
    INDEX idx_action (action),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- CREATE INDEXES FOR PERFORMANCE
-- =====================================================

-- Composite indexes for common queries
ALTER TABLE payments ADD INDEX idx_sender_status (sender, status);
ALTER TABLE payments ADD INDEX idx_receiver_status (receiver, status);
ALTER TABLE payments ADD INDEX idx_gateway_status (gateway_type, status);
ALTER TABLE payments ADD INDEX idx_created_completed (created_at, completed_at);

-- Audit indexes
ALTER TABLE payment_audit ADD INDEX idx_payment_action (payment_id, action);
ALTER TABLE payment_audit ADD INDEX idx_created_date (created_at);

-- =====================================================
-- CREATE VIEWS FOR COMMON QUERIES
-- =====================================================

-- View for payment statistics
CREATE OR REPLACE VIEW v_payment_stats AS
SELECT 
    DATE(created_at) as transaction_date,
    gateway_type,
    status,
    COUNT(*) as total_transactions,
    SUM(amount) as total_amount,
    AVG(amount) as avg_amount,
    MIN(amount) as min_amount,
    MAX(amount) as max_amount
FROM payments
GROUP BY DATE(created_at), gateway_type, status;

-- View for account transaction summary
CREATE OR REPLACE VIEW v_account_transactions AS
SELECT 
    sender as account,
    COUNT(*) as total_sent,
    SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) as completed_sent,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_sent,
    SUM(CASE WHEN status = 'COMPLETED' THEN amount ELSE 0 END) as total_amount_sent
FROM payments
GROUP BY sender
UNION ALL
SELECT 
    receiver as account,
    COUNT(*) as total_received,
    SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) as completed_received,
    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) as failed_received,
    SUM(CASE WHEN status = 'COMPLETED' THEN amount ELSE 0 END) as total_amount_received
FROM payments
GROUP BY receiver;

-- =====================================================
-- SAMPLE DATA (Optional)
-- =====================================================

-- Insert sample accounts
INSERT INTO accounts (account_holder, account_number, bank_name, email, phone, balance, account_status)
VALUES 
    ('John Doe', '1234567890', 'State Bank of India', 'john@example.com', '9876543210', 50000.00, 'ACTIVE'),
    ('Jane Smith', '0987654321', 'HDFC Bank', 'jane@example.com', '9876543211', 75000.00, 'ACTIVE'),
    ('Bob Johnson', '1111111111', 'ICICI Bank', 'bob@example.com', '9876543212', 100000.00, 'ACTIVE');

-- =====================================================
-- STORED PROCEDURES (Optional)
-- =====================================================

-- Procedure to mark payment as completed
DELIMITER $$
CREATE PROCEDURE sp_complete_payment(
    IN p_payment_id BIGINT,
    IN p_transaction_id VARCHAR(100)
)
BEGIN
    UPDATE payments
    SET status = 'COMPLETED',
        transaction_id = p_transaction_id,
        completed_at = NOW(),
        updated_at = NOW()
    WHERE id = p_payment_id;
END$$
DELIMITER ;

-- Procedure to mark payment as failed
DELIMITER $$
CREATE PROCEDURE sp_fail_payment(
    IN p_payment_id BIGINT,
    IN p_error_message VARCHAR(500)
)
BEGIN
    UPDATE payments
    SET status = 'FAILED',
        error_message = p_error_message,
        updated_at = NOW()
    WHERE id = p_payment_id;
END$$
DELIMITER ;

-- =====================================================
-- GRANT PERMISSIONS (For AWS RDS User)
-- =====================================================
-- Run this with admin credentials
-- GRANT ALL PRIVILEGES ON payments_db.* TO 'app_user'@'%';
-- FLUSH PRIVILEGES;
