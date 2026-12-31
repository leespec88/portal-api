ALTER TABLE tb_members
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';

ALTER TABLE tb_members
    ADD CONSTRAINT ck_tb_members_role CHECK (role IN ('ADMIN', 'USER'));
