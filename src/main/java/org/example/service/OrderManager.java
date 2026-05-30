package org.example.service;

import org.example.config.DBUtils;
import org.example.model.Customer;
import org.example.model.Order;
import org.example.model.OrderItem;
import org.example.model.Product;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

public class OrderManager {

    public OrderManager() {
    }

    public void addProduct(Product product) {
        validateProduct(product);
        String productName = product.getName().trim();
        BigDecimal productPrice = product.getPrice().setScale(2, java.math.RoundingMode.HALF_UP);

        String duplicateSql = "SELECT 1 FROM products WHERE LOWER(name) = LOWER(?)";
        String insertSql = "INSERT INTO products(name, price) VALUES (?, ?)";

        try (Connection connection = DBUtils.getConnection()) {
            if (exists(connection, duplicateSql, productName)) {
                throw new IllegalStateException("Product name already exists: " + productName);
            }

            try (PreparedStatement statement = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, productName);
                statement.setBigDecimal(2, productPrice);
                statement.executeUpdate();

                try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        product.setId(generatedKeys.getInt(1));
                    }
                }
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to add product", e);
        }
    }

    public void addCustomer(Customer customer) {
        validateCustomer(customer);
        String customerName = customer.getName().trim();
        String customerEmail = customer.getEmail().trim();

        String duplicateSql = "SELECT 1 FROM customers WHERE LOWER(email) = LOWER(?)";
        String insertSql = "INSERT INTO customers(name, email) VALUES (?, ?)";

        try (Connection connection = DBUtils.getConnection()) {
            if (exists(connection, duplicateSql, customerEmail)) {
                throw new IllegalStateException("Email already exists: " + customerEmail);
            }

            try (PreparedStatement statement = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, customerName);
                statement.setString(2, customerEmail);
                statement.executeUpdate();

                try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        customer.setId(generatedKeys.getInt(1));
                    }
                }
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to add customer", e);
        }
    }

    public void updateCustomer(int customerId, Customer customer) {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be greater than zero");
        }
        validateCustomer(customer);
        String customerName = customer.getName().trim();
        String customerEmail = customer.getEmail().trim();

        String checkExistsSql = "SELECT 1 FROM customers WHERE id = ?";
        String duplicateEmailSql = "SELECT 1 FROM customers WHERE LOWER(email) = LOWER(?) AND id <> ?";
        String updateSql = "UPDATE customers SET name = ?, email = ? WHERE id = ?";

        try (Connection connection = DBUtils.getConnection()) {
            if (!exists(connection, checkExistsSql, customerId)) {
                throw new NoSuchElementException("Customer not found: " + customerId);
            }

            try (PreparedStatement duplicateStatement = connection.prepareStatement(duplicateEmailSql)) {
                duplicateStatement.setString(1, customerEmail);
                duplicateStatement.setInt(2, customerId);
                try (ResultSet resultSet = duplicateStatement.executeQuery()) {
                    if (resultSet.next()) {
                        throw new IllegalStateException("Email already exists: " + customerEmail);
                    }
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                statement.setString(1, customerName);
                statement.setString(2, customerEmail);
                statement.setInt(3, customerId);
                statement.executeUpdate();
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to update customer", e);
        }
    }

    public void createOrder(Order order) {
        validateOrder(order);

        String customerExistsSql = "SELECT 1 FROM customers WHERE id = ?";
        String productSql = "SELECT id, name, price FROM products WHERE id = ?";
        String insertOrderSql = "INSERT INTO orders(customer_id, order_date, total_amount) VALUES (?, ?, ?)";
        String insertItemSql = "INSERT INTO order_items(order_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

        try (Connection connection = DBUtils.getConnection()) {
            connection.setAutoCommit(false);

            try {
                if (!exists(connection, customerExistsSql, order.getCustomerId())) {
                    throw new NoSuchElementException("Customer not found: " + order.getCustomerId());
                }

                BigDecimal totalAmount = BigDecimal.ZERO;
                List<OrderItem> resolvedItems = new ArrayList<>();

                for (OrderItem item : order.getItems()) {
                    if (item == null) {
                        throw new IllegalArgumentException("Order item cannot be null");
                    }
                    if (item.getProductId() == null || item.getProductId() <= 0) {
                        throw new IllegalArgumentException("Product ID must be greater than zero");
                    }
                    if (item.getQuantity() == null || item.getQuantity() <= 0) {
                        throw new IllegalArgumentException("Quantity must be greater than zero");
                    }

                    Product product = findProduct(connection, productSql, item.getProductId());
                    if (product == null) {
                        throw new NoSuchElementException("Product not found: " + item.getProductId());
                    }

                    OrderItem resolvedItem = new OrderItem();
                    resolvedItem.setProductId(product.getId());
                    resolvedItem.setQuantity(item.getQuantity());
                    resolvedItem.setUnitPrice(product.getPrice().setScale(2, java.math.RoundingMode.HALF_UP));
                    resolvedItems.add(resolvedItem);

                    totalAmount = totalAmount.add(resolvedItem.getLineTotal());
                }

                LocalDate orderDate = order.getOrderDate() != null ? order.getOrderDate() : LocalDate.now();
                totalAmount = totalAmount.setScale(2, java.math.RoundingMode.HALF_UP);

                int orderId;
                try (PreparedStatement statement = connection.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, order.getCustomerId());
                    statement.setDate(2, Date.valueOf(orderDate));
                    statement.setBigDecimal(3, totalAmount);
                    statement.executeUpdate();

                    try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                        if (!generatedKeys.next()) {
                            throw new SQLException("Failed to create order, no generated key returned");
                        }
                        orderId = generatedKeys.getInt(1);
                    }
                }

                try (PreparedStatement statement = connection.prepareStatement(insertItemSql)) {
                    for (OrderItem item : resolvedItems) {
                        statement.setInt(1, orderId);
                        statement.setInt(2, item.getProductId());
                        statement.setInt(3, item.getQuantity());
                        statement.setBigDecimal(4, item.getUnitPrice());
                        statement.addBatch();
                    }
                    statement.executeBatch();
                }

                connection.commit();
                order.setId(orderId);
                order.setOrderDate(orderDate);
                order.setTotalAmount(totalAmount);
                order.setItems(resolvedItems);
            }
            catch (Exception e) {
                try {
                    connection.rollback();
                }
                catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                if (e instanceof SQLException sqlException) {
                    throw new RuntimeException(
                            "Failed to create order: " + sqlException.getMessage() +
                                    " (SQLState=" + sqlException.getSQLState() + ")",
                            sqlException
                    );
                }
                throw new RuntimeException("Failed to create order: " + e.getMessage(), e);
            }
            finally {
                try {
                    connection.setAutoCommit(true);
                }
                catch (SQLException ignored) {
                    // If auto-commit cannot be restored, the connection is closing anyway.
                }
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to create order", e);
        }
    }

    public List<Product> listAllProducts() {
        String sql = "SELECT id, name, price FROM products ORDER BY id";
        List<Product> products = new ArrayList<>();

        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                products.add(mapProduct(resultSet));
            }
            return products;
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to list products", e);
        }
    }

    public List<Customer> listAllCustomers() {
        String sql = "SELECT id, name, email FROM customers ORDER BY id";
        List<Customer> customers = new ArrayList<>();

        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                customers.add(mapCustomer(resultSet));
            }
            return customers;
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to list customers", e);
        }
    }

    public Product getProductById(int productId) {
        if (productId <= 0) {
            throw new IllegalArgumentException("Product ID must be greater than zero");
        }

        String sql = "SELECT id, name, price FROM products WHERE id = ?";
        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, productId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapProduct(resultSet) : null;
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to find product", e);
        }
    }

    public Customer getCustomerById(int customerId) {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be greater than zero");
        }

        String sql = "SELECT id, name, email FROM customers WHERE id = ?";
        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapCustomer(resultSet) : null;
            }
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to find customer", e);
        }
    }

    public List<Order> listAllOrders() {
        String sql = """
                SELECT o.id,
                       o.customer_id,
                       c.name AS customer_name,
                       o.order_date,
                       o.total_amount
                FROM orders o
                JOIN customers c ON c.id = o.customer_id
                ORDER BY o.order_date DESC, o.id DESC
                """;
        List<Order> orders = new ArrayList<>();

        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                orders.add(mapOrderSummary(resultSet));
            }
            return orders;
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to list orders: " + e.getMessage(), e);
        }
    }

    public List<Order> getOrdersByCustomer(int customerId) {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be greater than zero");
        }

        if (getCustomerById(customerId) == null) {
            throw new NoSuchElementException("Customer not found: " + customerId);
        }

        String sql = """
                SELECT o.id,
                       o.customer_id,
                       c.name AS customer_name,
                       o.order_date,
                       o.total_amount
                FROM orders o
                JOIN customers c ON c.id = o.customer_id
                WHERE o.customer_id = ?
                ORDER BY o.order_date DESC, o.id DESC
                """;
        List<Order> orders = new ArrayList<>();

        try (Connection connection = DBUtils.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    orders.add(mapOrderSummary(resultSet));
                }
            }
            return orders;
        }
        catch (SQLException e) {
            throw new RuntimeException("Failed to find orders by customer: " + e.getMessage(), e);
        }
    }

    private void validateProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null");
        }
        if (product.getName() == null || product.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Product name cannot be empty");
        }
        if (product.getPrice() == null) {
            throw new IllegalArgumentException("Product price cannot be empty");
        }
        if (product.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Product price cannot be negative");
        }
    }

    private void validateCustomer(Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer cannot be null");
        }
        if (customer.getName() == null || customer.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Customer name cannot be empty");
        }
        if (customer.getEmail() == null || customer.getEmail().trim().isEmpty()) {
            throw new IllegalArgumentException("Customer email cannot be empty");
        }
        if (!isValidEmail(customer.getEmail().trim())) {
            throw new IllegalArgumentException("Invalid email format");
        }
    }

    private void validateOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order cannot be null");
        }
        if (order.getCustomerId() == null || order.getCustomerId() <= 0) {
            throw new IllegalArgumentException("Customer ID must be greater than zero");
        }
        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
    }

    private boolean exists(Connection connection, String sql, Object value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private Product findProduct(Connection connection, String sql, int productId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, productId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapProduct(resultSet) : null;
            }
        }
    }

    private Product mapProduct(ResultSet resultSet) throws SQLException {
        Product product = new Product();
        product.setId(resultSet.getInt("id"));
        product.setName(resultSet.getString("name"));
        product.setPrice(resultSet.getBigDecimal("price"));
        return product;
    }

    private Customer mapCustomer(ResultSet resultSet) throws SQLException {
        Customer customer = new Customer();
        customer.setId(resultSet.getInt("id"));
        customer.setName(resultSet.getString("name"));
        customer.setEmail(resultSet.getString("email"));
        return customer;
    }

    private Order mapOrderSummary(ResultSet resultSet) throws SQLException {
        Order order = new Order();
        order.setId(resultSet.getInt("id"));
        order.setCustomerId(resultSet.getInt("customer_id"));
        order.setCustomerName(resultSet.getString("customer_name"));
        Date date = resultSet.getDate("order_date");
        if (date != null) {
            order.setOrderDate(date.toLocalDate());
        }
        order.setTotalAmount(resultSet.getBigDecimal("total_amount"));
        return order;
    }

    private boolean isValidEmail(String email) {
        return email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }
}
