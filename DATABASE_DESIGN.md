# Payments Application - Database Design Documentation

## Overview
This document describes the database schema, architecture, and design patterns used in the Payments Spring Boot application with AWS RDS PostgreSQL integration.

---

## Table of Contents
1. [Database Schema](#database-schema)
2. [Entity Relationships](#entity-relationships)
3. [JPA Entities](#jpa-entities)
4. [Repository Pattern](#repository-pattern)
5. [Service Layer](#service-layer)
6. [API Endpoints](#api-endpoints)
7. [Database Performance](#database-performance)
8. [AWS RDS PostgreSQL Configuration](#aws-rds-postgresql-configuration)

---

## Database Schema

### Tables Overview

#### 1. **accounts** Table
Stores account holder information and balance tracking.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGSERIAL | PK | Unique account identifier (auto-increment) |
| account_holder | VARCHAR(100) | UNIQUE, NOT NULL | Account holder name |
| account_number | VARCHAR(30) | UNIQUE, NOT NULL | Bank account number |
| bank_name | VARCHAR(100) | NOT NULL | Associated bank name |
| email | VARCHAR(100) | NOT NULL | Contact email |
| phone | VARCHAR(20) | NOT NULL | Contact phone number |
| balance | DECIMAL(15,2) | NOT NULL, DEFAULT 0 | Account balance |
| account_status | VARCHAR(20) | NOT NULL, DEFAULT ACTIVE | ACTIVE, INACTIVE, SUSPENDED, CLOSED |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Record creation timestamp |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Last update timestamp |

**Indexes:**
- `idx_account_number` - For account number lookups
- `idx_email` - For email-based searches
- `idx_account_holder` - For account holder searches
- `idx_status` - For status-based queries

#### 2. **payments** Table
Core payment transaction records.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGSERIAL | PK | Unique payment identifier (auto-increment) |
| sender | VARCHAR(100) | NOT NULL, INDEXED | Payment sender |
| receiver | VARCHAR(100) | NOT NULL, INDEXED | Payment receiver |
| amount | DECIMAL(10,2) | NOT NULL | Payment amount |
| currency | VARCHAR(3) | NOT NULL | Currency code (INR, USD, etc.) |
| gateway_type | VARCHAR(20) | NOT NULL, INDEXED | Payment gateway (PAYTM, RAZORPAY) |
| status | VARCHAR(20) | NOT NULL, DEFAULT PENDING | PENDING, INITIATED, IN_PROGRESS, COMPLETED, FAILED, CANCELLED, REFUNDED |
| transaction_id | VARCHAR(100) | UNIQUE, NULLABLE | External transaction ID |
| reference_number | VARCHAR(100) | UNIQUE, NULLABLE | Internal reference |
| error_message | TEXT | NULLABLE | Error details if failed |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Payment creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Last update time |
| completed_at | TIMESTAMP | NULLABLE | Completion timestamp |
| retry_count | INT | DEFAULT 0 | Number of retry attempts |

**Indexes:**
- `idx_sender` - For sender lookups
- `idx_receiver` - For receiver lookups
- `idx_status` - For status filtering
- `idx_gateway_type` - For gateway filtering
- `idx_transaction_id` - For transaction tracking
- `idx_reference_number` - For reference lookups
- `idx_created_at` - For date range queries
- `idx_sender_status` (composite) - For common queries
- `idx_receiver_status` (composite) - For common queries

#### 3. **payment_audit** Table
Audit trail for payment transaction history.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGSERIAL | PK | Unique audit entry ID (auto-increment) |
| payment_id | BIGINT | FK -> payments, NOT NULL | Associated payment ID |
| action | VARCHAR(50) | NOT NULL, INDEXED | Action type (INITIATED, PROCESSING, COMPLETED, FAILED, ERROR) |
| status | VARCHAR(20) | NOT NULL | Status at time of action |
| details | TEXT | NULLABLE | Detailed information |
| response_code | VARCHAR(10) | NULLABLE | Gateway response code |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Audit entry timestamp |

**Indexes:**
- `idx_payment_id` - For audit lookup
- `idx_action` - For action filtering
- `idx_created_at` - For date range queries
- `idx_payment_action` (composite) - For payment-specific audits

---

## Entity Relationships

### ER Diagram
```
┌─────────────┐
│  accounts   │
├─────────────┤
│ id (PK)     │
│ name        │
│ email       │
│ balance     │
└─────────────┘
      │
      │ (Referenced by)
      ↓
┌──────────────────┐
│    payments      │
├──────────────────┤
│ id (PK)          │
│ sender (FK)      │──┐
│ receiver (FK)    │  ├─→ Linked through names
│ gateway_type     │  │
│ status           │  │
│ amount           │  │
└──────────────────┘  │
      │               │
      │ (Referenced)  │
      ↓               │
┌──────────────────┐  │
│ payment_audit    │←─┴─
├──────────────────┤
│ id (PK)          │
│ payment_id (FK)  │
│ action           │
│ status           │
│ details          │
└──────────────────┘
```

### Relationship Details

1. **payments ↔ payment_audit**
   - One-to-Many relationship
   - One payment has multiple audit entries
   - Cascade delete enabled (delete payment → delete audits)

2. **accounts ↔ payments** (Conceptual)
   - Sender and Receiver are referenced by account_holder name
   - Not a strict foreign key (allows flexibility)

---

## JPA Entities

### Payment Entity
```java
@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String sender;
    private String receiver;
    private BigDecimal amount;
    private String currency;
    private String gatewayType;
    
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    
    private String transactionId;
    private String referenceNumber;
    private String errorMessage;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime updatedAt;
    
    // ... other fields
}
```

### Account Entity
```java
@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true)
    private String accountHolder;
    
    private String accountNumber;
    private String bankName;
    private String email;
    private String phone;
    
    private BigDecimal balance;
    
    @Enumerated(EnumType.STRING)
    private AccountStatus status;
    
    // ... timestamps
}
```

### PaymentAudit Entity
```java
@Entity
@Table(name = "payment_audit")
public class PaymentAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long paymentId;
    private String action;
    private String status;
    private String details;
    private String responseCode;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;
}
```

---

## Repository Pattern

### PaymentRepository
```java
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByTransactionId(String transactionId);
    Optional<Payment> findByReferenceNumber(String referenceNumber);
    List<Payment> findBySender(String sender);
    List<Payment> findByReceiver(String receiver);
    List<Payment> findByStatus(PaymentStatus status);
    // ... custom query methods
}
```

### AccountRepository
```java
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(String accountNumber);
    Optional<Account> findByEmail(String email);
    Optional<Account> findByAccountHolder(String accountHolder);
    List<Account> findByStatus(AccountStatus status);
}
```

### PaymentAuditRepository
```java
@Repository
public interface PaymentAuditRepository extends JpaRepository<PaymentAudit, Long> {
    List<PaymentAudit> findByPaymentId(Long paymentId);
    List<PaymentAudit> findByAction(String action);
    List<PaymentAudit> findByPaymentIdAndCreatedAtBetween(...);
}
```

---

## Service Layer

### PaymentService Key Methods

```java
@Service
@Transactional
public class PaymentService {
    
    // Process new payment
    public boolean processPayment(PaymentRequest pr) { }
    
    // Retry failed payment
    public boolean retryPayment(Long paymentId, int maxRetries) { }
    
    // Query methods
    public Payment getPaymentById(Long id) { }
    public List<Payment> getPaymentsBySender(String sender) { }
    public List<Payment> getPaymentsByReceiver(String receiver) { }
    public List<Payment> getPaymentsByStatus(PaymentStatus status) { }
    
    // Audit methods
    public List<PaymentAudit> getPaymentAudit(Long paymentId) { }
}
```

**Features:**
- Automatic audit trail creation
- Transaction state tracking
- Error handling and recovery
- Retry mechanism for failed payments

---

## API Endpoints

### Payment Processing

**POST** `/api/payments/payNow`
```json
Request:
{
    "sender": "john@example.com",
    "receiver": "jane@example.com",
    "amount": 1000.00,
    "currency": "INR",
    "gatewayType": "PAYTM"
}

Response:
{
    "success": true,
    "message": "Payment processed successfully"
}
```

### Payment Queries

**GET** `/api/payments/{paymentId}`
- Get payment details

**GET** `/api/payments/sender/{sender}`
- Get all payments by sender

**GET** `/api/payments/receiver/{receiver}`
- Get all payments by receiver

**GET** `/api/payments/status/{status}`
- Get payments by status

**GET** `/api/payments/{paymentId}/audit`
- Get payment audit trail

**POST** `/api/payments/{paymentId}/retry?maxRetries=3`
- Retry failed payment

---

## Database Performance

### Optimization Strategies

#### 1. **Indexing Strategy**
- Single-column indexes for frequently searched fields
- Composite indexes for common query patterns
- PostgreSQL BTrees (default) for good performance

#### 2. **Query Optimization**
```sql
-- Good: Uses indexes
SELECT * FROM payments 
WHERE sender = 'john' AND status = 'COMPLETED'
LIMIT 100;

-- Using EXPLAIN to analyze
EXPLAIN ANALYZE
SELECT * FROM payments WHERE status = 'COMPLETED';
```

#### 3. **Pagination**
```java
Page<Payment> findBySender(String sender, Pageable pageable);
```

#### 4. **Connection Pooling**
- HikariCP configuration in application.properties
- Max pool size: 20-30
- Min idle: 5-10
- Connection timeout: 30-40 seconds

#### 5. **Batch Operations**
```properties
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
```

#### 6. **PostgreSQL-Specific Tuning**
```sql
-- Analyze table statistics
ANALYZE payments;

-- Reindex tables
REINDEX TABLE payments;

-- Vacuum table
VACUUM ANALYZE payments;
```

---

## AWS RDS PostgreSQL Configuration

### Connection Details
```properties
Database: PostgreSQL 15.x
Endpoint: payments-db-postgres.xxxxx.us-east-1.rds.amazonaws.com
Port: 5432
Username: postgres
Password: (stored in AWS Secrets Manager)
Driver: org.postgresql.Driver
Dialect: org.hibernate.dialect.PostgreSQLDialect
```

### Security
- SSL/TLS encryption in transit (sslmode=require)
- VPC security groups
- Encryption at rest
- Automated backups

### Backup Strategy
- Automated backups: 7-30 days retention
- Multi-AZ deployment for production
- Read replicas for scaling

### Monitoring
- CloudWatch metrics
- Performance Insights
- Enhanced Monitoring
- Slow query logs

---

## Best Practices

1. **Always use transactions for payment processing**
2. **Maintain comprehensive audit trails**
3. **Use parameterized queries (JPA handles this)**
4. **Implement connection pooling**
5. **Monitor database performance regularly**
6. **Plan capacity based on transaction volume**
7. **Use appropriate data types (DECIMAL for money)**
8. **Implement proper error handling and retry logic**
9. **Use PostgreSQL-native features like triggers for audit trail**
10. **Regularly analyze and reindex tables**

---

## PostgreSQL vs MySQL Considerations

### Advantages of PostgreSQL
- Better ACID compliance
- Native support for JSON/JSONB
- Advanced indexing (BRIN, GIST, GIN)
- Better query optimization
- Native triggers and functions
- More robust concurrency control
- Better for complex queries

### Migration Considerations
- Use `BIGSERIAL` instead of `BIGINT AUTO_INCREMENT`
- Use `TEXT` for large strings instead of `LONGTEXT`
- Use `ON CONFLICT` instead of `ON DUPLICATE KEY`
- PostgreSQL functions instead of MySQL stored procedures
- Different trigger syntax
- Different transaction handling

---

## Migration and Deployment

### Development
1. Use PostgreSQL locally or Docker
2. Auto-create schema with `ddl-auto=create-drop`

### Staging
1. Provision AWS RDS PostgreSQL instance
2. Run database-schema.sql
3. Set `ddl-auto=validate`

### Production
1. Set `ddl-auto=validate` (never auto-update)
2. Use environment variables for credentials
3. Enable encryption and backups
4. Monitor performance metrics
5. Use read replicas if needed

---

## Troubleshooting

### Connection Issues
- Check security group rules for port 5432
- Verify RDS endpoint
- Check credentials
- Verify VPC connectivity
- Check `sslmode` setting

### Performance Issues
- Check slow query logs with `log_statement`
- Review index usage with `EXPLAIN ANALYZE`
- Monitor connection pool
- Check for long transactions

### Data Consistency
- Enable transactions
- Use proper isolation levels
- Implement optimistic locking if needed
- Use PostgreSQL's native MVCC

---

## Database Schema

### Tables Overview

#### 1. **accounts** Table
Stores account holder information and balance tracking.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | Unique account identifier |
| account_holder | VARCHAR(100) | UNIQUE, NOT NULL | Account holder name |
| account_number | VARCHAR(30) | UNIQUE, NOT NULL | Bank account number |
| bank_name | VARCHAR(100) | NOT NULL | Associated bank name |
| email | VARCHAR(100) | NOT NULL | Contact email |
| phone | VARCHAR(20) | NOT NULL | Contact phone number |
| balance | DECIMAL(15,2) | NOT NULL, DEFAULT 0 | Account balance |
| account_status | VARCHAR(20) | NOT NULL, DEFAULT ACTIVE | ACTIVE, INACTIVE, SUSPENDED, CLOSED |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Record creation timestamp |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Last update timestamp |

**Indexes:**
- `idx_account_number` - For account number lookups
- `idx_email` - For email-based searches
- `idx_account_holder` - For account holder searches
- `idx_status` - For status-based queries

#### 2. **payments** Table
Core payment transaction records.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | Unique payment identifier |
| sender | VARCHAR(100) | NOT NULL, INDEXED | Payment sender |
| receiver | VARCHAR(100) | NOT NULL, INDEXED | Payment receiver |
| amount | DECIMAL(10,2) | NOT NULL | Payment amount |
| currency | VARCHAR(3) | NOT NULL | Currency code (INR, USD, etc.) |
| gateway_type | VARCHAR(20) | NOT NULL, INDEXED | Payment gateway (PAYTM, RAZORPAY) |
| status | VARCHAR(20) | NOT NULL, DEFAULT PENDING | PENDING, INITIATED, IN_PROGRESS, COMPLETED, FAILED, CANCELLED, REFUNDED |
| transaction_id | VARCHAR(100) | UNIQUE, NULLABLE | External transaction ID |
| reference_number | VARCHAR(100) | UNIQUE, NULLABLE | Internal reference |
| error_message | LONGTEXT | NULLABLE | Error details if failed |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Payment creation time |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Last update time |
| completed_at | TIMESTAMP | NULLABLE | Completion timestamp |
| retry_count | INT | DEFAULT 0 | Number of retry attempts |

**Indexes:**
- `idx_sender` - For sender lookups
- `idx_receiver` - For receiver lookups
- `idx_status` - For status filtering
- `idx_gateway_type` - For gateway filtering
- `idx_transaction_id` - For transaction tracking
- `idx_reference_number` - For reference lookups
- `idx_created_at` - For date range queries
- `idx_sender_status` (composite) - For common queries
- `idx_receiver_status` (composite) - For common queries

#### 3. **payment_audit** Table
Audit trail for payment transaction history.

| Column | Type | Constraints | Description |
|--------|------|-----------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | Unique audit entry ID |
| payment_id | BIGINT | FK -> payments, NOT NULL | Associated payment ID |
| action | VARCHAR(50) | NOT NULL, INDEXED | Action type (INITIATED, PROCESSING, COMPLETED, FAILED, ERROR) |
| status | VARCHAR(20) | NOT NULL | Status at time of action |
| details | LONGTEXT | NULLABLE | Detailed information |
| response_code | VARCHAR(10) | NULLABLE | Gateway response code |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW | Audit entry timestamp |

**Indexes:**
- `idx_payment_id` - For audit lookup
- `idx_action` - For action filtering
- `idx_created_at` - For date range queries
- `idx_payment_action` (composite) - For payment-specific audits

---

## Entity Relationships

### ER Diagram
```
┌─────────────┐
│  accounts   │
├─────────────┤
│ id (PK)     │
│ name        │
│ email       │
│ balance     │
└─────────────┘
      │
      │ (Referenced by)
      ↓
┌──────────────────┐
│    payments      │
├──────────────────┤
│ id (PK)          │
│ sender (FK)      │──┐
│ receiver (FK)    │  ├─→ Linked through names
│ gateway_type     │  │
│ status           │  │
│ amount           │  │
└──────────────────┘  │
      │               │
      │ (Referenced)  │
      ↓               │
┌──────────────────┐  │
│ payment_audit    │←─┴─
├──────────────────┤
│ id (PK)          │
│ payment_id (FK)  │
│ action           │
│ status           │
│ details          │
└──────────────────┘
```

### Relationship Details

1. **payments ↔ payment_audit**
   - One-to-Many relationship
   - One payment has multiple audit entries
   - Cascade delete enabled (delete payment → delete audits)

2. **accounts ↔ payments** (Conceptual)
   - Sender and Receiver are referenced by account_holder name
   - Not a strict foreign key (allows flexibility)

---

## JPA Entities

### Payment Entity
```java
@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String sender;
    private String receiver;
    private BigDecimal amount;
    private String currency;
    private String gatewayType;
    
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    
    private String transactionId;
    private String referenceNumber;
    private String errorMessage;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime updatedAt;
    
    // ... other fields
}
```

### Account Entity
```java
@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true)
    private String accountHolder;
    
    private String accountNumber;
    private String bankName;
    private String email;
    private String phone;
    
    private BigDecimal balance;
    
    @Enumerated(EnumType.STRING)
    private AccountStatus status;
    
    // ... timestamps
}
```

### PaymentAudit Entity
```java
@Entity
@Table(name = "payment_audit")
public class PaymentAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long paymentId;
    private String action;
    private String status;
    private String details;
    private String responseCode;
    
    @Temporal(TemporalType.TIMESTAMP)
    private LocalDateTime createdAt;
}
```

---

## Repository Pattern

### PaymentRepository
```java
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByTransactionId(String transactionId);
    Optional<Payment> findByReferenceNumber(String referenceNumber);
    List<Payment> findBySender(String sender);
    List<Payment> findByReceiver(String receiver);
    List<Payment> findByStatus(PaymentStatus status);
    // ... custom query methods
}
```

### AccountRepository
```java
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByAccountNumber(String accountNumber);
    Optional<Account> findByEmail(String email);
    Optional<Account> findByAccountHolder(String accountHolder);
    List<Account> findByStatus(AccountStatus status);
}
```

### PaymentAuditRepository
```java
@Repository
public interface PaymentAuditRepository extends JpaRepository<PaymentAudit, Long> {
    List<PaymentAudit> findByPaymentId(Long paymentId);
    List<PaymentAudit> findByAction(String action);
    List<PaymentAudit> findByPaymentIdAndCreatedAtBetween(...);
}
```

---

## Service Layer

### PaymentService Key Methods

```java
@Service
@Transactional
public class PaymentService {
    
    // Process new payment
    public boolean processPayment(PaymentRequest pr) { }
    
    // Retry failed payment
    public boolean retryPayment(Long paymentId, int maxRetries) { }
    
    // Query methods
    public Payment getPaymentById(Long id) { }
    public List<Payment> getPaymentsBySender(String sender) { }
    public List<Payment> getPaymentsByReceiver(String receiver) { }
    public List<Payment> getPaymentsByStatus(PaymentStatus status) { }
    
    // Audit methods
    public List<PaymentAudit> getPaymentAudit(Long paymentId) { }
}
```

**Features:**
- Automatic audit trail creation
- Transaction state tracking
- Error handling and recovery
- Retry mechanism for failed payments

---

## API Endpoints

### Payment Processing

**POST** `/api/payments/payNow`
```json
Request:
{
    "sender": "john@example.com",
    "receiver": "jane@example.com",
    "amount": 1000.00,
    "currency": "INR",
    "gatewayType": "PAYTM"
}

Response:
{
    "success": true,
    "message": "Payment processed successfully"
}
```

### Payment Queries

**GET** `/api/payments/{paymentId}`
- Get payment details

**GET** `/api/payments/sender/{sender}`
- Get all payments by sender

**GET** `/api/payments/receiver/{receiver}`
- Get all payments by receiver

**GET** `/api/payments/status/{status}`
- Get payments by status

**GET** `/api/payments/{paymentId}/audit`
- Get payment audit trail

**POST** `/api/payments/{paymentId}/retry?maxRetries=3`
- Retry failed payment

---

## Database Performance

### Optimization Strategies

#### 1. **Indexing Strategy**
- Single-column indexes for frequently searched fields
- Composite indexes for common query patterns
- Avoid over-indexing (impacts write performance)

#### 2. **Query Optimization**
```sql
-- Good: Uses indexes
SELECT * FROM payments 
WHERE sender = 'john' AND status = 'COMPLETED'
LIMIT 100;

-- Bad: No index on this pattern
SELECT * FROM payments 
WHERE error_message LIKE '%timeout%';
```

#### 3. **Pagination**
```java
Page<Payment> findBySender(String sender, Pageable pageable);
```

#### 4. **Connection Pooling**
- HikariCP configuration in application.properties
- Max pool size: 20-30
- Min idle: 5-10
- Connection timeout: 30-40 seconds

#### 5. **Batch Operations**
```properties
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
```

---

## AWS RDS Configuration

### Connection Details
```properties
Database: MySQL 8.0.35
Endpoint: payments-db.xxxxx.us-east-1.rds.amazonaws.com
Port: 3306
Username: admin
Password: (stored in AWS Secrets Manager)
```

### Security
- SSL/TLS encryption in transit
- VPC security groups
- Encryption at rest
- Automated backups

### Backup Strategy
- Automated backups: 7-30 days retention
- Multi-AZ deployment for production
- Read replicas for scaling

### Monitoring
- CloudWatch metrics
- Performance Insights
- Enhanced Monitoring
- Slow query logs

---

## Best Practices

1. **Always use transactions for payment processing**
2. **Maintain comprehensive audit trails**
3. **Use parameterized queries (JPA handles this)**
4. **Implement connection pooling**
5. **Monitor database performance regularly**
6. **Plan capacity based on transaction volume**
7. **Use appropriate data types (DECIMAL for money)**
8. **Implement proper error handling and retry logic**

---

## Migration and Deployment

### Development
1. Use H2 in-memory database for testing
2. Auto-create schema with `ddl-auto=create-drop`

### Staging
1. Provision AWS RDS instance
2. Run database-schema.sql
3. Set `ddl-auto=validate`

### Production
1. Set `ddl-auto=validate` (never auto-update)
2. Use environment variables for credentials
3. Enable encryption and backups
4. Monitor performance metrics

---

## Troubleshooting

### Connection Issues
- Check security group rules
- Verify RDS endpoint
- Check credentials
- Verify VPC connectivity

### Performance Issues
- Check slow query logs
- Review index usage
- Monitor connection pool
- Check for long transactions

### Data Consistency
- Enable transactions
- Use proper isolation levels
- Implement optimistic locking if needed
