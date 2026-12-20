-- ===== Внешняя система поставщиков (имитатор) =====
create table supplier (
    id   varchar(50)  primary key,
    name varchar(200) not null
);

create table supplier_product (
    supplier_id  varchar(50)  not null references supplier (id),
    product_id   varchar(50)  not null,
    product_name varchar(200) not null,
    unit         varchar(10)  not null,
    primary key (supplier_id, product_id)
);

-- Входящие заказы в «системе поставщика»: ключ идемпотентности не даёт задвоить заказ при повторной отправке
create table supplier_inbox (
    submission_key varchar(100) primary key,
    supplier_id    varchar(50)  not null,
    payload        jsonb        not null,
    received_at    timestamptz  not null,
    attempts       integer      not null default 1
);

-- ===== Purchasing: заказ поставщику =====
create sequence supply_order_seq start 1;

create table supply_order (
    id               bigint      primary key,
    supplier_id      varchar(50) not null references supplier (id),
    status           varchar(20) not null,
    created_at       timestamptz not null,
    expected_date    date,
    rejection_reason text,
    version          bigint      not null
);

create table supply_order_line (
    supply_order_id bigint        not null references supply_order (id) on delete cascade,
    line_no         integer       not null,
    product_id      varchar(50)   not null,
    product_name    varchar(200)  not null,
    unit            varchar(10)   not null,
    quantity        numeric(14,3) not null check (quantity > 0),
    primary key (supply_order_id, line_no)
);

-- ===== Purchasing: поставка =====
create sequence delivery_seq start 1;

create table delivery (
    id              bigint      primary key,
    supply_order_id bigint      not null unique references supply_order (id),
    supplier_id     varchar(50) not null,
    status          varchar(20) not null,
    check_passed    boolean,
    note            text,
    created_at      timestamptz not null,
    version         bigint      not null
);

create table delivery_line (
    delivery_id  bigint        not null references delivery (id) on delete cascade,
    line_no      integer       not null,
    product_id   varchar(50)   not null,
    product_name varchar(200)  not null,
    unit         varchar(10)   not null,
    quantity     numeric(14,3) not null check (quantity > 0),
    expiry_date  date,
    primary key (delivery_id, line_no)
);

-- ===== Модель чтения «Поставщики и потребность» (наполняется CriticalStockLevelReached) =====
create table replenishment_need (
    product_id      varchar(50)   primary key,
    product_name    varchar(200)  not null,
    unit            varchar(10)   not null,
    usable_quantity numeric(14,3) not null,
    critical_level  numeric(14,3) not null,
    raised_at       timestamptz   not null,
    resolved_at     timestamptz,
    resolution      varchar(200)
);
