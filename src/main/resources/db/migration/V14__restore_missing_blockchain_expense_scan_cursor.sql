CREATE TABLE IF NOT EXISTS public.blockchain_expense_scan_cursor (
    chain_id BIGINT PRIMARY KEY,
    last_scanned_block BIGINT NOT NULL
);
