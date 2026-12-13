-- Small retail demo dataset for trying MBI indicators against SQL Server.
IF DB_ID(N'mbi_demo') IS NULL
    CREATE DATABASE mbi_demo;
GO
USE mbi_demo;
GO

IF OBJECT_ID(N'dbo.product', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.product (
        id       INT PRIMARY KEY,
        name     VARCHAR(100) NOT NULL,
        category VARCHAR(50)  NOT NULL,
        price    DECIMAL(10,2) NOT NULL
    );
    CREATE TABLE dbo.customer (
        id      INT PRIMARY KEY,
        name    VARCHAR(100) NOT NULL,
        city    VARCHAR(50),
        country VARCHAR(50)
    );
    CREATE TABLE dbo.sale (
        id          INT PRIMARY KEY,
        product_id  INT NOT NULL REFERENCES dbo.product(id),
        customer_id INT NOT NULL REFERENCES dbo.customer(id),
        sale_date   DATE NOT NULL,
        quantity    INT NOT NULL
    );

    INSERT INTO dbo.product (id, name, category, price) VALUES
        (1, 'Laptop Pro 14',  'Electronics', 1299.00),
        (2, 'Wireless Mouse', 'Electronics',   39.90),
        (3, 'Standing Desk',  'Furniture',    449.00),
        (4, 'Office Chair',   'Furniture',    299.00),
        (5, 'Notebook Set',   'Stationery',    12.50);

    INSERT INTO dbo.customer (id, name, city, country) VALUES
        (1, 'Ana Silva',    'Sao Paulo', 'Brazil'),
        (2, 'John Smith',   'New York',  'USA'),
        (3, 'Maria Lopez',  'Madrid',    'Spain'),
        (4, 'Kenji Tanaka', 'Tokyo',     'Japan');

    INSERT INTO dbo.sale (id, product_id, customer_id, sale_date, quantity) VALUES
        (1,  1, 1, '2026-01-05', 2),
        (2,  2, 1, '2026-01-05', 5),
        (3,  3, 2, '2026-01-12', 1),
        (4,  4, 3, '2026-02-02', 4),
        (5,  5, 4, '2026-02-15', 10),
        (6,  1, 2, '2026-02-20', 1),
        (7,  2, 3, '2026-03-01', 8),
        (8,  4, 4, '2026-03-03', 2),
        (9,  3, 1, '2026-03-10', 1),
        (10, 5, 2, '2026-03-11', 3),
        (11, 1, 3, '2026-03-15', 1),
        (12, 2, 4, '2026-03-18', 6);
END
GO
