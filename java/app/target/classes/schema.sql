-- CardDemo Postgres schema
CREATE TABLE IF NOT EXISTS customers (
  cust_id    INTEGER PRIMARY KEY,
  first_name TEXT,
  last_name  TEXT,
  addr1      TEXT,
  addr2      TEXT,
  addr3      TEXT,
  fico_score TEXT
);

CREATE TABLE IF NOT EXISTS accounts (
  acct_id            BIGINT PRIMARY KEY,
  curr_bal           NUMERIC(14,2) NOT NULL DEFAULT 0,
  curr_cycle_credit  NUMERIC(14,2) NOT NULL DEFAULT 0,
  curr_cycle_debit   NUMERIC(14,2) NOT NULL DEFAULT 0,
  credit_limit       NUMERIC(14,2) NOT NULL DEFAULT 0,
  expiration_date    CHAR(10)
);

CREATE TABLE IF NOT EXISTS cardxref (
  card_num  TEXT PRIMARY KEY,
  acct_id   BIGINT NOT NULL,
  cust_id   INTEGER NOT NULL,
  CONSTRAINT fk_cardxref_acct FOREIGN KEY (acct_id) REFERENCES accounts(acct_id) ON DELETE CASCADE,
  CONSTRAINT fk_cardxref_cust FOREIGN KEY (cust_id) REFERENCES customers(cust_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS transactions (
  id             TEXT PRIMARY KEY,
  type_cd        CHAR(2),
  cat_cd         INTEGER,
  source         TEXT,
  desc_txt       TEXT,
  amt            NUMERIC(14,2),
  merchant_id    TEXT,
  merchant_name  TEXT,
  merchant_city  TEXT,
  merchant_zip   TEXT,
  card_num       TEXT REFERENCES cardxref(card_num) ON DELETE CASCADE,
  orig_ts        TEXT,
  proc_ts        TEXT
);

CREATE INDEX IF NOT EXISTS ix_tran_card ON transactions(card_num);

CREATE TABLE IF NOT EXISTS tran_cat_bal (
  acct_id BIGINT NOT NULL,
  type_cd CHAR(2) NOT NULL,
  cat_cd INTEGER NOT NULL,
  bal NUMERIC(14,2) NOT NULL DEFAULT 0,
  PRIMARY KEY (acct_id, type_cd, cat_cd),
  CONSTRAINT fk_tcb_acct FOREIGN KEY (acct_id) REFERENCES accounts(acct_id) ON DELETE CASCADE
);
