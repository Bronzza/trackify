-- Change role to VARCHAR so the full OrganizationRole enum (OWNER, ADMIN, MEMBER) can be stored
ALTER TABLE OrganizationInvite MODIFY COLUMN role VARCHAR(10) NOT NULL DEFAULT 'MEMBER';

-- Add status, created_by, created_at
ALTER TABLE OrganizationInvite
    ADD COLUMN status     VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    ADD COLUMN created_by INT          NULL,
    ADD COLUMN created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD CONSTRAINT fk_invite_created_by FOREIGN KEY (created_by) REFERENCES User(user_id);
