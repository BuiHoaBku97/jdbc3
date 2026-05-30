-- MySQL / MariaDB script for shop_db
-- Table names are plural to match the current Java code:
-- products, customers, orders, order_items

CREATE TABLE products (
                          id serial PRIMARY KEY,
                          name VARCHAR(255) NOT NULL,
                          price DECIMAL(10,2) NOT NULL
);

CREATE TABLE customers (
                           id serial PRIMARY KEY,
                           name VARCHAR(255) NOT NULL,
                           email VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE orders (
                        id serial PRIMARY KEY,
                        customer_id INT NOT NULL,
                        order_date DATE NOT NULL,
                        total_amount DECIMAL(12,2) NOT NULL,
                        CONSTRAINT fk_orders_customer
                            FOREIGN KEY (customer_id) REFERENCES customers(id)
                                ON DELETE RESTRICT
                                ON UPDATE CASCADE
);

CREATE TABLE order_items (
                             id serial PRIMARY KEY,
                             order_id INT NOT NULL,
                             product_id INT NOT NULL,
                             quantity INT NOT NULL,
                             unit_price DECIMAL(10,2) NOT NULL,
                             CONSTRAINT fk_order_items_order
                                 FOREIGN KEY (order_id) REFERENCES orders(id)
                                     ON DELETE CASCADE
                                     ON UPDATE CASCADE,
                             CONSTRAINT fk_order_items_product
                                 FOREIGN KEY (product_id) REFERENCES products(id)
                                     ON DELETE RESTRICT
                                     ON UPDATE CASCADE
);
