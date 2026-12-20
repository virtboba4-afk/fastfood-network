-- ===== Демонстрационные данные: один ресторан, локальный склад, прямые поставки =====

insert into menu_item (id, name, category, price, available) values
    (1, 'Чизбургер',            'Бургеры',  189.00, true),
    (2, 'Двойной бургер',       'Бургеры',  329.00, true),
    (3, 'Куриный бургер',       'Бургеры',  219.00, true),
    (4, 'Картофель фри',        'Закуски',  119.00, true),
    (5, 'Наггетсы, 6 шт.',      'Закуски',  159.00, true),
    (6, 'Салат овощной',        'Закуски',  149.00, true),
    (7, 'Кола 0,4 л',           'Напитки',   99.00, true),
    (8, 'Морс 0,4 л',           'Напитки',  109.00, true),
    (9, 'Мороженое рожок',      'Десерты',   79.00, true),
    (10, 'Пирожок с вишней (сезонный)', 'Десерты', 89.00, false);

insert into supplier (id, name) values
    ('MEATCO',  'ООО «Мясной двор»'),
    ('FRESH',   'ООО «Свежие овощи»'),
    ('BAKERY',  'АО «Хлебозавод №5»');

insert into supplier_product (supplier_id, product_id, product_name, unit) values
    ('MEATCO', 'BEEF-PATTY',   'Котлета говяжья',      'кг'),
    ('MEATCO', 'CHICKEN',      'Филе куриное',         'кг'),
    ('MEATCO', 'CHEESE',       'Сыр чеддер',           'кг'),
    ('FRESH',  'POTATO',       'Картофель',            'кг'),
    ('FRESH',  'TOMATO',       'Томаты',               'кг'),
    ('FRESH',  'LETTUCE',      'Салат айсберг',        'кг'),
    ('FRESH',  'CHEESE',       'Сыр чеддер',           'кг'),
    ('BAKERY', 'BUN',          'Булочка для бургера',  'шт');

insert into stock_item (product_id, product_name, unit, critical_level, stock_version, version) values
    ('BEEF-PATTY', 'Котлета говяжья',     'кг', 5,  2, 1),
    ('CHICKEN',    'Филе куриное',        'кг', 4,  1, 1),
    ('CHEESE',     'Сыр чеддер',          'кг', 2,  1, 1),
    ('POTATO',     'Картофель',           'кг', 10, 2, 1),
    ('TOMATO',     'Томаты',              'кг', 3,  1, 1),
    ('LETTUCE',    'Салат айсберг',       'кг', 2,  1, 1),
    ('BUN',        'Булочка для бургера', 'шт', 50, 1, 1);

-- Партии с разными сроками: удобно показывать FEFO и списание просрочки
insert into stock_batch (product_id, receipt_key, quantity, expiry_date, received_at) values
    ('BEEF-PATTY', 'demo/beef-1',    3.000,  current_date + 2,  now() - interval '3 days'),
    ('BEEF-PATTY', 'demo/beef-2',    4.000,  current_date + 6,  now() - interval '1 day'),
    ('CHICKEN',    'demo/chicken-1', 6.500,  current_date + 4,  now() - interval '2 days'),
    ('CHEESE',     'demo/cheese-1',  2.500,  current_date + 20, now() - interval '5 days'),
    ('POTATO',     'demo/potato-1',  8.000,  current_date + 1,  now() - interval '6 days'),
    ('POTATO',     'demo/potato-2',  15.000, current_date + 12, now() - interval '1 day'),
    ('TOMATO',     'demo/tomato-1',  4.000,  current_date + 3,  now() - interval '2 days'),
    ('LETTUCE',    'demo/lettuce-1', 1.500,  current_date + 2,  now() - interval '2 days'),
    ('BUN',        'demo/bun-1',     120,    current_date + 5,  now() - interval '1 day');

-- Салата уже меньше критического уровня — менеджер видит потребность сразу после запуска
insert into replenishment_need (product_id, product_name, unit, usable_quantity, critical_level, raised_at) values
    ('LETTUCE', 'Салат айсберг', 'кг', 1.500, 2.000, now() - interval '2 hours');

-- Номера заказов посетителей начинаются со 101, чтобы не путать с номерами меню
select setval('customer_order_seq', 100);
