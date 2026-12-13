-- Small retail demo dataset for trying MBI indicators against PostgreSQL.
-- Runs once, on first initialization of the volume.

CREATE SCHEMA IF NOT EXISTS mbi_demo;

CREATE TABLE mbi_demo.product (
    id       INTEGER PRIMARY KEY,
    name     VARCHAR(100) NOT NULL,
    category VARCHAR(50)  NOT NULL,
    price    NUMERIC(10,2) NOT NULL
);

CREATE TABLE mbi_demo.customer (
    id      INTEGER PRIMARY KEY,
    name    VARCHAR(100) NOT NULL,
    city    VARCHAR(50),
    country VARCHAR(50)
);

CREATE TABLE mbi_demo.sale (
    id          INTEGER PRIMARY KEY,
    product_id  INTEGER NOT NULL REFERENCES mbi_demo.product(id),
    customer_id INTEGER NOT NULL REFERENCES mbi_demo.customer(id),
    sale_date   DATE NOT NULL,
    quantity    INTEGER NOT NULL
);

INSERT INTO mbi_demo.product (id, name, category, price) VALUES
    (1, 'Laptop Pro 14',  'Electronics', 1299.00),
    (2, 'Wireless Mouse', 'Electronics',   39.90),
    (3, 'Standing Desk',  'Furniture',    449.00),
    (4, 'Office Chair',   'Furniture',    299.00),
    (5, 'Notebook Set',   'Stationery',    12.50);

INSERT INTO mbi_demo.customer (id, name, city, country) VALUES
    (1, 'Ana Silva',    'Sao Paulo', 'Brazil'),
    (2, 'John Smith',   'New York',  'USA'),
    (3, 'Maria Lopez',  'Madrid',    'Spain'),
    (4, 'Kenji Tanaka', 'Tokyo',     'Japan');

INSERT INTO mbi_demo.sale (id, product_id, customer_id, sale_date, quantity) VALUES
    (1,  1, 1, DATE '2026-01-05', 2),
    (2,  2, 1, DATE '2026-01-05', 5),
    (3,  3, 2, DATE '2026-01-12', 1),
    (4,  4, 3, DATE '2026-02-02', 4),
    (5,  5, 4, DATE '2026-02-15', 10),
    (6,  1, 2, DATE '2026-02-20', 1),
    (7,  2, 3, DATE '2026-03-01', 8),
    (8,  4, 4, DATE '2026-03-03', 2),
    (9,  3, 1, DATE '2026-03-10', 1),
    (10, 5, 2, DATE '2026-03-11', 3),
    (11, 1, 3, DATE '2026-03-15', 1),
    (12, 2, 4, DATE '2026-03-18', 6);
