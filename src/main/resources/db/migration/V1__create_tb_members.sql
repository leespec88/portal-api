CREATE TABLE tb_members (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_tb_members PRIMARY KEY (id),
    CONSTRAINT uk_tb_members_email UNIQUE (email),
    CONSTRAINT ck_tb_members_status CHECK (status IN ('ACTIVE', 'DEACTIVATED'))
);
