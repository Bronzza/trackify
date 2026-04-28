-- ================================
-- User
-- ================================
CREATE TABLE User
(
    user_id       INT PRIMARY KEY AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL UNIQUE,
    display_name  VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255),
    auth_provider ENUM('EMAIL', 'GOOGLE') NOT NULL,
    role          VARCHAR(30) NOT NULL DEFAULT 'ROLE_USER',
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
)
;
CREATE TABLE Organization
(
    organization_id INT PRIMARY KEY AUTO_INCREMENT,
    name            VARCHAR(255) NOT NULL,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      INT       DEFAULT NULL, -- FK to User
    updated_by      INT       DEFAULT NULL, -- FK to User

    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
CREATE TABLE OrganizationUserMapping
(
    organization_id INT NOT NULL,
    user_id         INT NOT NULL,
    role            ENUM('OWNER', 'ADMIN', 'MEMBER') DEFAULT 'MEMBER',
    joined_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (organization_id, user_id),
    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id),
    FOREIGN KEY (user_id) REFERENCES User (user_id)
)
;
CREATE TABLE OrganizationInvite (
    invite_id       INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    email           VARCHAR(255) NOT NULL,
    token           VARCHAR(255) NOT NULL UNIQUE,
    role            ENUM('ADMIN', 'MEMBER') DEFAULT 'MEMBER',
    expires_at      TIMESTAMP,
    CONSTRAINT uq_invite_org_email UNIQUE (organization_id, email),
    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id)
);
-- ================================
-- Account
-- ================================
CREATE TABLE Account
(
    account_id      INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT          NOT NULL,
    name            VARCHAR(255) NOT NULL,
    balance         DECIMAL(15, 2) DEFAULT 0,
    created_at      TIMESTAMP      DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      INT            DEFAULT NULL,
    updated_by      INT            DEFAULT NULL,

    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id),
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
-- ================================
-- Categories
-- ================================
CREATE TABLE Category
(
    category_id        INT PRIMARY KEY AUTO_INCREMENT,
    organization_id    INT          NOT NULL,
    name               VARCHAR(255) NOT NULL,
    type               ENUM('INCOME', 'EXPENSE') NOT NULL,
    parent_category_id INT NULL,
    created_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by         INT       DEFAULT NULL,
    updated_by         INT       DEFAULT NULL,
    CONSTRAINT uq_category_org_name_parent UNIQUE (organization_id, name, parent_category_id),
    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id), -- CHANGED
    FOREIGN KEY (parent_category_id) REFERENCES Category (category_id),
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
-- ================================
-- Scheduled Transactions
-- ================================
CREATE TABLE ScheduledTransaction
(
    schedule_id         INT PRIMARY KEY AUTO_INCREMENT,
    account_id          INT            NOT NULL,
    category_id         INT            NOT NULL,
    description         VARCHAR(500),
    amount              DECIMAL(15, 2) NOT NULL,
    frequency           ENUM('DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY', 'CUSTOM') NOT NULL,
    start_date          DATE           NOT NULL,
    end_date            DATE NULL,
    last_generated_date DATE NULL,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by          INT       DEFAULT NULL,
    updated_by          INT       DEFAULT NULL,
    FOREIGN KEY (account_id) REFERENCES Account (account_id),
    FOREIGN KEY (category_id) REFERENCES Category (category_id),
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
-- ================================
-- Transactions
-- ================================
CREATE TABLE Transaction
(
    transaction_id        INT PRIMARY KEY AUTO_INCREMENT,
    account_id            INT            NOT NULL,
    transaction_type      ENUM('INCOME', 'EXPENSE', 'TRANSFER_OUT', 'TRANSFER_IN') NOT NULL,
    amount                DECIMAL(15, 2) NOT NULL,
    currency_code         CHAR(3) NULL, -- ISO 4217 code like 'THB', 'USD'
    converted_amount      DECIMAL(15, 2),
    category_id           INT NULL,     -- nullable for transfers
    description           VARCHAR(500),
    transaction_date      DATETIME       NOT NULL,
    is_recurring_instance BOOLEAN   DEFAULT FALSE,
    recurring_schedule_id INT NULL,
    image_url             VARCHAR(1000),
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by            INT       DEFAULT NULL,
    updated_by            INT       DEFAULT NULL,
    FOREIGN KEY (account_id) REFERENCES Account (account_id),
    FOREIGN KEY (category_id) REFERENCES Category (category_id),
    FOREIGN KEY (recurring_schedule_id) REFERENCES ScheduledTransaction (schedule_id),
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
-- ================================
-- Tag & TransactionTag
-- ================================
CREATE TABLE Tag
(
    tag_id          INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT         NOT NULL,
    name            VARCHAR(50) NOT NULL,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by          INT       DEFAULT NULL,
    updated_by          INT       DEFAULT NULL,
    CONSTRAINT uq_tag_org_name UNIQUE (organization_id, name),
    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id)
);

CREATE TABLE TransactionTagMapping
(
    transaction_id INT NOT NULL,
    tag_id         INT NOT NULL,
    PRIMARY KEY (transaction_id, tag_id),
    -- Added ON DELETE CASCADE to automatically delete mapping rows when a transaction is deleted.
    FOREIGN KEY (transaction_id) REFERENCES Transaction (transaction_id) ON DELETE CASCADE,
    -- Added ON DELETE CASCADE to automatically delete mapping rows when a tag is deleted.
    FOREIGN KEY (tag_id) REFERENCES Tag (tag_id) ON DELETE CASCADE
)
;
-- ================================
-- Budget
-- ================================
CREATE TABLE Budget
(
    budget_id     INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT            NOT NULL,
    category_id   INT NULL,
    budget_amount DECIMAL(15, 2) NOT NULL,
    period_type   ENUM('DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY', 'CUSTOM') NULL,
    start_date    DATE           NOT NULL,
    end_date      DATE NULL,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by    INT       DEFAULT NULL,
    updated_by    INT       DEFAULT NULL,

    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id), -- CHANGED
    FOREIGN KEY (category_id) REFERENCES Category (category_id),
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
-- ================================
-- Goal
-- ================================
CREATE TABLE Goal
(
    goal_id              INT PRIMARY KEY AUTO_INCREMENT,
    organization_id      INT            NOT NULL,
    goal_name            VARCHAR(255)   NOT NULL,
    target_amount        DECIMAL(15, 2) NOT NULL,
    current_saved_amount DECIMAL(15, 2) DEFAULT 0,
    target_date          DATE NULL,
    created_at           TIMESTAMP      DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by           INT            DEFAULT NULL,
    updated_by           INT            DEFAULT NULL,

    FOREIGN KEY (organization_id) REFERENCES Organization (organization_id), -- CHANGED
    FOREIGN KEY (created_by) REFERENCES User (user_id),
    FOREIGN KEY (updated_by) REFERENCES User (user_id)
)
;
