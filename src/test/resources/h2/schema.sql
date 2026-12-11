-- =====================================================================
--  MediTrace test schema for H2 (MODE=MySQL), adapted from sql/schema.sql.
--  Same tables, columns, keys and constraints; MySQL-only syntax removed
--  (ENGINE, column COMMENTs, CREATE DATABASE / USE).
-- =====================================================================

CREATE TABLE users (
    user_id        BIGINT        NOT NULL AUTO_INCREMENT,
    username       VARCHAR(30)   NOT NULL,
    email          VARCHAR(120)  NOT NULL,
    password_hash  VARCHAR(255)  NOT NULL,
    full_name      VARCHAR(100)  NOT NULL,
    role           ENUM('MANUFACTURER','DISTRIBUTOR','PHARMACY') NOT NULL,
    company        VARCHAR(120)  NOT NULL,
    city           VARCHAR(60)   NOT NULL,
    license_no     VARCHAR(40)   NULL,
    public_key      VARCHAR(600)   NULL,
    private_key_enc VARCHAR(2500)  NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE batches (
    batch_id         BIGINT         NOT NULL AUTO_INCREMENT,
    batch_no         VARCHAR(20)    NOT NULL,
    medicine_name    VARCHAR(100)   NOT NULL,
    strength         VARCHAR(30)    NOT NULL,
    dosage_form      VARCHAR(30)    NOT NULL,
    manufacturer_id  BIGINT         NOT NULL,
    mfg_date         DATE           NOT NULL,
    expiry_date      DATE           NOT NULL,
    mrp              DECIMAL(10, 2) NOT NULL,
    pack_count       INT            NOT NULL,
    created_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (batch_id),
    CONSTRAINT uq_batches_batch_no UNIQUE (batch_no),
    CONSTRAINT fk_batches_manufacturer FOREIGN KEY (manufacturer_id) REFERENCES users (user_id),
    CONSTRAINT chk_batches_dates CHECK (expiry_date > mfg_date),
    CONSTRAINT chk_batches_mrp   CHECK (mrp > 0),
    CONSTRAINT chk_batches_count CHECK (pack_count > 0)
);

CREATE TABLE packs (
    pack_id            BIGINT       NOT NULL AUTO_INCREMENT,
    pack_code          VARCHAR(40)  NOT NULL,
    batch_id           BIGINT       NOT NULL,
    status             ENUM('IN_CHAIN','IN_TRANSIT','SOLD') NOT NULL DEFAULT 'IN_CHAIN',
    current_holder_id  BIGINT       NULL,
    sold_city          VARCHAR(60)  NULL,
    sold_at            DATETIME     NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (pack_id),
    CONSTRAINT uq_packs_code UNIQUE (pack_code),
    CONSTRAINT fk_packs_batch  FOREIGN KEY (batch_id) REFERENCES batches (batch_id),
    CONSTRAINT fk_packs_holder FOREIGN KEY (current_holder_id) REFERENCES users (user_id)
);

CREATE TABLE blocks (
    block_index  INT           NOT NULL,
    prev_hash    CHAR(64)      NOT NULL,
    hash         CHAR(64)      NOT NULL,
    nonce        BIGINT        NOT NULL,
    `timestamp`  BIGINT        NOT NULL,
    data_json    TEXT          NOT NULL,
    signature    VARCHAR(512)  NULL,
    PRIMARY KEY (block_index),
    CONSTRAINT uq_blocks_hash UNIQUE (hash)
);

CREATE TABLE transactions (
    tx_id         BIGINT        NOT NULL AUTO_INCREMENT,
    batch_id      BIGINT        NOT NULL,
    tx_type       ENUM('REGISTER','HANDOVER') NOT NULL,
    from_user_id  BIGINT        NOT NULL,
    to_user_id    BIGINT        NULL,
    quantity      INT           NOT NULL,
    tx_time       DATETIME      NOT NULL,
    block_index   INT           NULL,
    remarks       VARCHAR(255)  NULL,
    received_at   DATETIME      NULL,
    signature     VARCHAR(512)  NULL,
    PRIMARY KEY (tx_id),
    CONSTRAINT uq_transactions_block UNIQUE (block_index),
    CONSTRAINT fk_tx_batch FOREIGN KEY (batch_id) REFERENCES batches (batch_id),
    CONSTRAINT fk_tx_from  FOREIGN KEY (from_user_id) REFERENCES users (user_id),
    CONSTRAINT fk_tx_to    FOREIGN KEY (to_user_id) REFERENCES users (user_id),
    CONSTRAINT fk_tx_block FOREIGN KEY (block_index) REFERENCES blocks (block_index),
    CONSTRAINT chk_tx_quantity CHECK (quantity > 0)
);

CREATE TABLE scans (
    scan_id     BIGINT       NOT NULL AUTO_INCREMENT,
    pack_code   VARCHAR(40)  NOT NULL,
    pack_id     BIGINT       NULL,
    result      ENUM('GENUINE','TAMPERED','POSSIBLE_FAKE','NOT_FOUND') NOT NULL,
    city        VARCHAR(60)  NULL,
    ip_address  VARCHAR(45)  NULL,
    user_agent  VARCHAR(255) NULL,
    scanned_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (scan_id),
    CONSTRAINT fk_scans_pack FOREIGN KEY (pack_id) REFERENCES packs (pack_id) ON DELETE SET NULL
);

CREATE TABLE reports (
    report_id       BIGINT         NOT NULL AUTO_INCREMENT,
    pack_code       VARCHAR(40)    NOT NULL,
    scan_id         BIGINT         NULL,
    reporter_name   VARCHAR(100)   NULL,
    reporter_phone  VARCHAR(15)    NULL,
    city            VARCHAR(60)    NULL,
    description     VARCHAR(1000)  NOT NULL,
    status          ENUM('OPEN','INVESTIGATING','CLOSED') NOT NULL DEFAULT 'OPEN',
    created_at      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (report_id),
    CONSTRAINT fk_reports_scan FOREIGN KEY (scan_id) REFERENCES scans (scan_id) ON DELETE SET NULL
);

CREATE TABLE recalls (
    recall_id    BIGINT        NOT NULL AUTO_INCREMENT,
    batch_id     BIGINT        NOT NULL,
    issued_by    BIGINT        NOT NULL,
    reason       VARCHAR(500)  NOT NULL,
    severity     ENUM('CLASS_I','CLASS_II','CLASS_III') NOT NULL,
    recall_date  DATE          NOT NULL,
    active       BOOLEAN       NOT NULL DEFAULT TRUE,
    PRIMARY KEY (recall_id),
    CONSTRAINT fk_recalls_batch  FOREIGN KEY (batch_id) REFERENCES batches (batch_id),
    CONSTRAINT fk_recalls_issuer FOREIGN KEY (issued_by) REFERENCES users (user_id)
);

CREATE TABLE transaction_packs (
    tx_id    BIGINT  NOT NULL,
    pack_id  BIGINT  NOT NULL,
    PRIMARY KEY (tx_id, pack_id),
    CONSTRAINT fk_tx_packs_tx   FOREIGN KEY (tx_id) REFERENCES transactions (tx_id),
    CONSTRAINT fk_tx_packs_pack FOREIGN KEY (pack_id) REFERENCES packs (pack_id)
);
