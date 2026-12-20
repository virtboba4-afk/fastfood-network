-- ===== Inventory: запасы по партиям =====
create table stock_item (
    product_id         varchar(50)   primary key,
    product_name       varchar(200)  not null,
    unit               varchar(10)   not null,
    critical_level     numeric(14,3) not null check (critical_level >= 0),
    -- версия запаса: растёт при каждом движении, по ней проверяется устаревший подсчёт
    stock_version      bigint        not null default 0,
    -- последний подсчёт инвентаризации, ожидающий корректировки
    pending_counted    numeric(14,3),
    pending_book       numeric(14,3),
    pending_counted_at timestamptz,
    pending_stock_version bigint,
    version            bigint        not null
);

create table stock_batch (
    id          bigserial     primary key,
    product_id  varchar(50)   not null references stock_item (product_id),
    -- ключ поступления: страховка на уровне БД от повторного оприходования
    receipt_key varchar(200)  not null unique,
    quantity    numeric(14,3) not null check (quantity >= 0),
    expiry_date date          not null,
    received_at timestamptz   not null
);
create index stock_batch_product_idx on stock_batch (product_id);
