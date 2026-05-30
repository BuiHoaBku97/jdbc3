package org.example;

import org.example.model.Customer;
import org.example.model.Order;
import org.example.model.OrderItem;
import org.example.model.Product;
import org.example.service.OrderManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class Main {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            OrderManager orderManager = new OrderManager();
            boolean running = true;

            while (running) {
                printMenu();
                String choice = scanner.nextLine().trim();

                try {
                    switch (choice) {
                        case "1":
                            handleAddProduct(scanner, orderManager);
                            break;
                        case "2":
                            handleAddCustomer(scanner, orderManager);
                            break;
                        case "3":
                            handleUpdateCustomer(scanner, orderManager);
                            break;
                        case "4":
                            handleCreateOrder(scanner, orderManager);
                            break;
                        case "5":
                            handleListAllOrders(orderManager);
                            break;
                        case "6":
                            handleFindOrdersByCustomer(scanner, orderManager);
                            break;
                        case "7":
                            running = false;
                            System.out.println("Goodbye!");
                            break;
                        default:
                            System.out.println("Invalid choice. Please try again.");
                    }
                }
                catch (IllegalArgumentException | IllegalStateException | NoSuchElementException e) {
                    System.out.println("Error: " + e.getMessage());
                }
                catch (RuntimeException e) {
                    System.out.println("System error: " + e.getMessage());
                }
            }
        }
        catch (RuntimeException e) {
            System.out.println("Application startup failed: " + e.getMessage());
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("========= SHOP OPERATION MENU =========");
        System.out.println("1. Add product");
        System.out.println("2. Add customer");
        System.out.println("3. Update customer");
        System.out.println("4. Create order");
        System.out.println("5. List all orders");
        System.out.println("6. Find orders by customer");
        System.out.println("7. Exit");
        System.out.print("Choose an option: ");
    }

    private static void handleAddProduct(Scanner scanner, OrderManager orderManager) {
        String name = readRequiredString(scanner, "Product name: ");
        BigDecimal price = readBigDecimal(scanner, "Product price: ");

        Product product = new Product();
        product.setName(name);
        product.setPrice(price);
        orderManager.addProduct(product);

        System.out.println("Product added successfully. Generated ID: " + product.getId());
    }

    private static void handleAddCustomer(Scanner scanner, OrderManager orderManager) {
        String name = readRequiredString(scanner, "Customer name: ");
        String email = readRequiredString(scanner, "Customer email: ");

        Customer customer = new Customer();
        customer.setName(name);
        customer.setEmail(email);
        orderManager.addCustomer(customer);

        System.out.println("Customer added successfully. Generated ID: " + customer.getId());
    }

    private static void handleUpdateCustomer(Scanner scanner, OrderManager orderManager) {
        int customerId = readInt(scanner, "Customer ID to update: ");
        String name = readRequiredString(scanner, "New customer name: ");
        String email = readRequiredString(scanner, "New customer email: ");

        Customer customer = new Customer();
        customer.setName(name);
        customer.setEmail(email);
        orderManager.updateCustomer(customerId, customer);

        System.out.println("Customer updated successfully.");
    }

    private static void handleCreateOrder(Scanner scanner, OrderManager orderManager) {
        int customerId = readInt(scanner, "Customer ID: ");
        int itemCount = readPositiveInt(scanner, "Number of items: ");

        Order order = new Order();
        order.setCustomerId(customerId);
        order.setOrderDate(LocalDate.now());

        for (int i = 1; i <= itemCount; i++) {
            System.out.println("Item " + i + ":");
            int productId = readInt(scanner, "  Product ID: ");
            int quantity = readPositiveInt(scanner, "  Quantity: ");

            OrderItem item = new OrderItem();
            item.setProductId(productId);
            item.setQuantity(quantity);
            order.addItem(item);
        }

        orderManager.createOrder(order);

        System.out.println("Order created successfully.");
        System.out.println("Order ID: " + order.getId());
        System.out.println("Order date: " + formatDate(order.getOrderDate()));
        System.out.println("Total amount: " + formatMoney(order.getTotalAmount()));
    }

    private static void handleListAllOrders(OrderManager orderManager) {
        List<Order> orders = orderManager.listAllOrders();
        printOrders(orders);
    }

    private static void handleFindOrdersByCustomer(Scanner scanner, OrderManager orderManager) {
        int customerId = readInt(scanner, "Customer ID: ");
        List<Order> orders = orderManager.getOrdersByCustomer(customerId);
        printOrders(orders);
    }

    private static void printOrders(List<Order> orders) {
        System.out.println();
        System.out.println("----------- ORDERS -----------");
        if (orders.isEmpty()) {
            System.out.println("No orders found.");
            return;
        }
        System.out.printf("%-5s %-25s %-20s %-15s%n", "ID", "Customer", "Order Date", "Total");
        for (Order order : orders) {
            System.out.printf("%-5d %-25s %-20s %-15s%n",
                    order.getId(),
                    order.getCustomerName(),
                    formatDate(order.getOrderDate()),
                    formatMoney(order.getTotalAmount()));
        }
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "-" : date.format(DATE_FORMATTER);
    }

    private static String formatMoney(BigDecimal value) {
        return value == null ? "0.00" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static String readRequiredString(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("Input cannot be empty. Please try again.");
        }
    }

    private static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            try {
                return Integer.parseInt(value);
            }
            catch (NumberFormatException e) {
                System.out.println("Invalid number. Please enter an integer.");
            }
        }
    }

    private static int readPositiveInt(Scanner scanner, String prompt) {
        while (true) {
            int value = readInt(scanner, prompt);
            if (value > 0) {
                return value;
            }
            System.out.println("Value must be greater than zero.");
        }
    }

    private static BigDecimal readBigDecimal(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            try {
                BigDecimal number = new BigDecimal(value);
                if (number.compareTo(BigDecimal.ZERO) < 0) {
                    System.out.println("Value cannot be negative.");
                    continue;
                }
                return number;
            }
            catch (NumberFormatException e) {
                System.out.println("Invalid decimal number. Please try again.");
            }
        }
    }
}
