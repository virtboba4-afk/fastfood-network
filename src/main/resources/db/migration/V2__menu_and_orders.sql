-- ===== Menu (контекст развития, демонстрационные данные) =====
create table menu_item (
    id        bigint        primary key,
    name      varchar(200)  not null,
    category  varchar(100)  not null,
    price     numeric(12,2) not null check (price >= 0),
    available boolean       not null default true
);

-- ===== Orders: заказ посетителя =====
create sequence customer_order_seq start 1;

create table customer_order (
    id         bigint      primary key,
    status     varchar(20) not null,
    created_at timestamptz not null,
    version    bigint      not null
);
create index customer_order_status_idx on customer_order (status);

create table customer_order_line (
    order_id     bigint        not null references customer_order (id) on delete cascade,
    line_no      integer       not null,
    menu_item_id bigint        not null,
    name         varchar(200)  not null, -- зафиксированное название
    unit_price   numeric(12,2) not null, -- зафиксированная цена
    quantity     integer       not null check (quantity > 0),
    ready        boolean       not null default false,
    primary key (order_id, line_no)
);

-- История состояний заказа (только добавление)
create table customer_order_history (
    order_id bigint      not null references customer_order (id) on delete cascade,
    seq      integer     not null,
    status   varchar(20) not null,
    at       timestamptz not null,
    primary key (order_id, seq)
);
