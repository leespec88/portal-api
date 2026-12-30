ALTER TABLE tb_members
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE tb_members
    ADD CONSTRAINT ck_tb_members_email_lower CHECK (email = lower(email));
