CREATE TABLE tb_refresh_tokens (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY,
    member_id  BIGINT      NOT NULL,
    family_id  UUID        NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_tb_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_tb_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_tb_refresh_tokens_member FOREIGN KEY (member_id) REFERENCES tb_members (id)
);

CREATE INDEX idx_tb_refresh_tokens_member_id ON tb_refresh_tokens (member_id);
CREATE INDEX idx_tb_refresh_tokens_family_id ON tb_refresh_tokens (family_id);
