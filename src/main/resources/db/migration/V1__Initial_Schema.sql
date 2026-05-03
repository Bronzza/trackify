-- ================================
-- User
-- ================================
CREATE TABLE User (
    user_id       INT PRIMARY KEY AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL UNIQUE,
    display_name  VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255),
    auth_provider ENUM('EMAIL', 'GOOGLE') NOT NULL,
    role          VARCHAR(30) NOT NULL DEFAULT 'ROLE_USER',
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- ================================
-- Organization
-- ================================
CREATE TABLE Organization (
    organization_id INT PRIMARY KEY AUTO_INCREMENT,
    name            VARCHAR(255) NOT NULL,
    type            ENUM('PERSONAL', 'SHARED') NOT NULL DEFAULT 'SHARED',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      INT,
    updated_by      INT,

    FOREIGN KEY (created_by) REFERENCES User(user_id),
    FOREIGN KEY (updated_by) REFERENCES User(user_id)
);

CREATE TABLE OrganizationUserMapping (
    organization_id INT NOT NULL,
    user_id         INT NOT NULL,
    role            ENUM('OWNER', 'ADMIN', 'MEMBER') DEFAULT 'MEMBER',
    joined_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (organization_id, user_id),

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id),
    FOREIGN KEY (user_id) REFERENCES User(user_id)
);

CREATE TABLE OrganizationInvite (
    invite_id       INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    email           VARCHAR(255) NOT NULL,
    token           VARCHAR(255) NOT NULL UNIQUE,
    role            VARCHAR(10) NOT NULL DEFAULT 'MEMBER',
    status          VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    expires_at      TIMESTAMP,
    created_by      INT,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id),
    FOREIGN KEY (created_by) REFERENCES User(user_id)
);

-- ================================
-- Account
-- ================================
CREATE TABLE Account (
    account_id      INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    name            VARCHAR(255) NOT NULL,
    balance         DECIMAL(15, 2) DEFAULT 0,
    currency        CHAR(3) NOT NULL DEFAULT 'USD',
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by      INT,
    updated_by      INT,

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id),
    FOREIGN KEY (created_by) REFERENCES User(user_id),
    FOREIGN KEY (updated_by) REFERENCES User(user_id)
);

-- ================================
-- Category
-- ================================
CREATE TABLE Category (
    category_id        INT PRIMARY KEY AUTO_INCREMENT,
    organization_id    INT NOT NULL,
    name               VARCHAR(255) NOT NULL,
    type               ENUM('INCOME', 'EXPENSE') NOT NULL,
    parent_category_id INT,
    created_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by         INT,
    updated_by         INT,

    CONSTRAINT uq_category_org_name_parent UNIQUE (organization_id, name, parent_category_id),

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id),
    FOREIGN KEY (parent_category_id) REFERENCES Category(category_id),
    FOREIGN KEY (created_by) REFERENCES User(user_id),
    FOREIGN KEY (updated_by) REFERENCES User(user_id)
);

-- ================================
-- Transaction
-- ================================
CREATE TABLE `Transaction` (
    transaction_id        INT PRIMARY KEY AUTO_INCREMENT,
    account_id            INT NOT NULL,
    organization_id       INT NOT NULL,
    transaction_type      ENUM('INCOME', 'EXPENSE', 'TRANSFER_OUT', 'TRANSFER_IN') NOT NULL,
    amount                DECIMAL(15, 2) NOT NULL,
    currency_code         CHAR(3),
    converted_amount      DECIMAL(15, 2),
    category_id           INT,
    description           VARCHAR(500),
    transaction_date      DATETIME NOT NULL,
    transfer_id           VARCHAR(36),
    idempotency_key       VARCHAR(255),
    budget_id             INT NULL,
    goal_id               INT NULL,
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by            INT,
    updated_by            INT,

    FOREIGN KEY (account_id) REFERENCES Account(account_id),
    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id),
    FOREIGN KEY (category_id) REFERENCES Category(category_id),

    CONSTRAINT uq_transaction_org_idempotency UNIQUE (organization_id, idempotency_key)
);

CREATE INDEX idx_transaction_account ON `Transaction`(account_id);
CREATE INDEX idx_transaction_category ON `Transaction`(category_id);
CREATE INDEX idx_transaction_date ON `Transaction`(transaction_date);

-- ================================
-- Tag
-- ================================
CREATE TABLE Tag (
    tag_id          INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    name            VARCHAR(50) NOT NULL,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_tag_org_name UNIQUE (organization_id, name),

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id)
);

CREATE TABLE TransactionTagMapping (
    transaction_id INT NOT NULL,
    tag_id         INT NOT NULL,
    PRIMARY KEY (transaction_id, tag_id),

    FOREIGN KEY (transaction_id) REFERENCES `Transaction`(transaction_id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id) REFERENCES Tag(tag_id) ON DELETE CASCADE
);

-- ================================
-- Budget
-- ================================
CREATE TABLE Budget (
    budget_id       INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    budget_name     VARCHAR(100) NOT NULL DEFAULT '',
    budget_amount   DECIMAL(15, 2) NOT NULL,
    period_type     ENUM('DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY', 'CUSTOM'),
    start_date      DATE NOT NULL,
    end_date        DATE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id)
);

-- Budget → Category (AUTO tracking)
CREATE TABLE BudgetCategoryMapping (
    budget_id   INT NOT NULL,
    category_id INT NOT NULL,
    PRIMARY KEY (budget_id, category_id),

    FOREIGN KEY (budget_id) REFERENCES Budget(budget_id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES Category(category_id) ON DELETE CASCADE
);

-- Budget → Transaction (MANUAL overrides)
CREATE TABLE BudgetTransactionMapping (
    budget_id      INT NOT NULL,
    transaction_id INT NOT NULL,
    PRIMARY KEY (budget_id, transaction_id),

    FOREIGN KEY (budget_id) REFERENCES Budget(budget_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES `Transaction`(transaction_id) ON DELETE CASCADE
);

-- ================================
-- Goal
-- ================================
CREATE TABLE Goal (
    goal_id         INT PRIMARY KEY AUTO_INCREMENT,
    organization_id INT NOT NULL,
    goal_name       VARCHAR(255) NOT NULL,
    target_amount   DECIMAL(15, 2) NOT NULL,
    target_date     DATE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    FOREIGN KEY (organization_id) REFERENCES Organization(organization_id)
);

-- Goal → Transactions (source of truth)
CREATE TABLE GoalTransactionMapping (
    goal_id         INT NOT NULL,
    transaction_id  INT NOT NULL,
    PRIMARY KEY (goal_id, transaction_id),

    FOREIGN KEY (goal_id) REFERENCES Goal(goal_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES `Transaction`(transaction_id) ON DELETE CASCADE
);

-- FK constraints added after Budget/Goal tables exist
ALTER TABLE `Transaction` ADD CONSTRAINT fk_transaction_budget FOREIGN KEY (budget_id) REFERENCES Budget(budget_id) ON DELETE SET NULL;
ALTER TABLE `Transaction` ADD CONSTRAINT fk_transaction_goal FOREIGN KEY (goal_id) REFERENCES Goal(goal_id) ON DELETE SET NULL;