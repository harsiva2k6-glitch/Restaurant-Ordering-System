//restaurant
import java.util.*;
import java.util.stream.Collectors;

public class Main {
    private static final Scanner in = new Scanner(System.in);
    private static final Restaurant shop = new Restaurant();

    public static void main(String[] args) {
        shop.loadSampleData();
        while (true) {
            System.out.println("\n--- RESTAURANT (" + shop.getRates() + ") ---\n"
                + "Customer: 1.Menu 2.Search 3.New order\n"
                + "Kitchen : 4.Orders 5.Update status\n"
                + "Cashier : 6.Cancel 7.Pay 8.Receipt\n"
                + "Admin   : 9.Add item 10.Availability 11.Price 12.Rates\n0.Exit");
            try {
                switch (number("Choice: ")) {
                    case 1 -> shop.getMenu().forEach(System.out::println);
                    case 2 -> {
                        var found = shop.search(text("Name or category: "));
                        if (found.isEmpty()) System.out.println("No available items found.");
                        found.forEach(System.out::println);
                    }
                    case 3 -> createOrder();
                    case 4 -> shop.getOrders().forEach(o ->
                            System.out.println("#" + o.getId() + " " + o.getStatus()));
                    case 5 -> {
                        Order o = order();
                        o.updateStatus(OrderStatus.valueOf(
                                text("PREPARING/READY/SERVED: ").toUpperCase()));
                        System.out.println("Status updated.");
                    }
                    case 6 -> {
                        order().updateStatus(OrderStatus.CANCELLED);
                        System.out.println("Order cancelled.");
                    }
                    case 7 -> pay();
                    case 8 -> System.out.println(order().getReceipt());
                    case 9 -> addItem();
                    case 10 -> {
                        MenuItem m = shop.findItem(number("Item ID: "));
                        m.setAvailable(!m.isAvailable());
                        System.out.println(m);
                    }
                    case 11 -> {
                        shop.findItem(number("Item ID: ")).setPrice(decimal("New price: "));
                        System.out.println("Price updated.");
                    }
                    case 12 -> {
                        shop.setRates(decimal("Tax %: "), decimal("Service %: "));
                        System.out.println("Rates updated.");
                    }
                    case 0 -> {
                        System.out.println("Thank you!");
                        return;
                    }
                    default -> System.out.println("Invalid choice.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Error: please enter a valid number.");
            } catch (OrderException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (IllegalArgumentException e) {
                System.out.println("Error: unknown option.");
            }
        }
    }

    private static void createOrder() {
        Order order = shop.newOrder(text("Customer name: "),
                number("1.Dine-in 2.Takeaway: ") == 2);
        shop.getMenu().forEach(System.out::println);
        int id;
        while ((id = number("Item ID (0 to finish): ")) != 0) {
            try {
                order.addItem(shop.findItem(id), number("Quantity: "));
                System.out.println("Added.");
            } catch (OrderException | NumberFormatException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
        shop.place(order);
        System.out.println("Order placed." + order.getReceipt());
    }

    private static void addItem() {
        int id = number("New ID: ");
        String name = text("Name: ");
        Category c = Category.valueOf(text("VEG/NON_VEG/BEVERAGE/DESSERT: ").toUpperCase());
        double price = decimal("Price: ");
        shop.addMenuItem(switch (c) {
            case BEVERAGE -> new Beverage(id, name, price);
            case DESSERT -> new Dessert(id, name, price);
            default -> new FoodItem(id, name, c, price);
        });
        System.out.println("Item added.");
    }

    private static void pay() {
        Order o = order();
        System.out.printf("Amount due: Rs.%.2f%n", o.getTotal());
        int mode = number("1.Cash 2.UPI: ");
        if (mode != 1 && mode != 2) throw new OrderException("Invalid payment method.");
        o.pay(mode == 1 ? new CashPayment(decimal("Cash given: ")) : new UpiPayment());
        System.out.println("Payment successful.");
    }

    private static Order order() { return shop.findOrder(number("Order ID: ")); }

    private static String text(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) System.exit(0);
        return in.nextLine().trim();
    }

    private static int number(String prompt) { return Integer.parseInt(text(prompt)); }
    private static double decimal(String prompt) { return Double.parseDouble(text(prompt)); }
}

enum Category { VEG, NON_VEG, BEVERAGE, DESSERT }

enum OrderStatus {
    PLACED, PREPARING, READY, SERVED, CANCELLED;

    // One step forward only; cancel only while PLACED
    public boolean canMoveTo(OrderStatus next) {
        switch (this) {
            case PLACED:    return next == PREPARING || next == CANCELLED;
            case PREPARING: return next == READY;
            case READY:     return next == SERVED;
            default:        return false;
        }
    }
}

// Raised when a business rule is broken
class OrderException extends RuntimeException {
    public OrderException(String message) { super(message); }
}

abstract class MenuItem {
    private final int id;
    private final String name;
    private final Category category;
    private double price;
    private boolean available = true;

    protected MenuItem(int id, String name, Category category, double price) {
        if (id <= 0) throw new OrderException("Item ID must be positive.");
        if (name == null || name.isBlank()) throw new OrderException("Item name is required.");
        this.id = id;
        this.name = name.trim();
        this.category = category;
        setPrice(price);
    }

    public final void setPrice(double price) {
        if (!Double.isFinite(price) || price <= 0)
            throw new OrderException("Price must be positive.");
        this.price = price;
    }

    public abstract int getPrepMinutes();
    public abstract double getPackingCharge();

    public void setAvailable(boolean available) { this.available = available; }
    public boolean isAvailable() { return available; }
    public int getId() { return id; }
    public String getName() { return name; }
    public Category getCategory() { return category; }
    public double getPrice() { return price; }

    @Override
    public String toString() {
        return String.format("%-4d %-20s %-9s Rs.%8.2f  %2d min  %s", id, name, category,
                price, getPrepMinutes(), available ? "Available" : "Unavailable");
    }
}

class FoodItem extends MenuItem {
    public FoodItem(int id, String name, Category category, double price) {
        super(id, name, category, price);
        if (category != Category.VEG && category != Category.NON_VEG)
            throw new OrderException("Food must be VEG or NON_VEG.");
    }
    @Override public int getPrepMinutes() { return getCategory() == Category.VEG ? 15 : 25; }
    @Override public double getPackingCharge() { return 10; }
}

class Beverage extends MenuItem {
    public Beverage(int id, String name, double price) {
        super(id, name, Category.BEVERAGE, price);
    }
    @Override public int getPrepMinutes() { return 5; }
    @Override public double getPackingCharge() { return 5; }
}

class Dessert extends MenuItem {
    public Dessert(int id, String name, double price) {
        super(id, name, Category.DESSERT, price);
    }
    @Override public int getPrepMinutes() { return 10; }
    @Override public double getPackingCharge() { return 8; }
}

// Only a display name is stored
class Customer {
    private final String name;

    public Customer(String name) {
        if (name == null || name.isBlank())
            throw new OrderException("Customer name is required.");
        this.name = name.trim();
    }
    public String getName() { return name; }
}

class OrderItem {
    private final MenuItem item;
    private final double unitPrice;   // fixed at ordering time
    private int quantity;

    public OrderItem(MenuItem item, int quantity) {
        this.item = item;
        this.unitPrice = item.getPrice();
        addQuantity(quantity);
    }

    public void addQuantity(int extra) {
        if (extra <= 0 || extra > 100)
            throw new OrderException("Quantity must be from 1 to 100.");
        quantity += extra;
    }
    public MenuItem getItem() { return item; }
    public int getQuantity() { return quantity; }
    public double getUnitPrice() { return unitPrice; }
    public double getTotal() { return unitPrice * quantity; }
}

abstract class Order {
    private final int id;
    private final Customer customer;
    private final double taxPercent;
    private final List<OrderItem> items = new ArrayList<>();
    private OrderStatus status = OrderStatus.PLACED;
    private String paymentNote;

    protected Order(int id, Customer customer, double taxPercent) {
        this.id = id;
        this.customer = customer;
        this.taxPercent = taxPercent;
    }

    public void addItem(MenuItem item, int quantity) {
        if (!item.isAvailable())
            throw new OrderException(item.getName() + " is unavailable.");
        for (OrderItem line : items) {
            if (line.getItem() == item) {
                line.addQuantity(quantity);
                return;
            }
        }
        items.add(new OrderItem(item, quantity));
    }

    // Each service type has its own extra charge (polymorphism)
    public abstract double getExtraCharge();
    public abstract String getChargeLabel();
    public abstract String getType();

    public double getSubtotal() { return items.stream().mapToDouble(OrderItem::getTotal).sum(); }
    public double getTax() { return round(getSubtotal() * taxPercent / 100); }
    public double getTotal() { return round(getSubtotal() + getTax() + getExtraCharge()); }
    protected static double round(double v) { return Math.round(v * 100) / 100.0; }

    public void updateStatus(OrderStatus next) {
        if (!status.canMoveTo(next))
            throw new OrderException("Cannot change status from " + status + " to " + next + ".");
        if (next == OrderStatus.CANCELLED && isPaid())
            throw new OrderException("A paid order cannot be cancelled.");
        status = next;
    }

    public void pay(Payable method) {
        if (status == OrderStatus.CANCELLED) throw new OrderException("Order is cancelled.");
        if (isPaid()) throw new OrderException("Order is already paid.");
        paymentNote = method.pay(getTotal());
    }

    public boolean isPaid() { return paymentNote != null; }
    public int getId() { return id; }
    public OrderStatus getStatus() { return status; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }

    public String getReceipt() {
        StringBuilder r = new StringBuilder("\n============= RECEIPT =============\n");
        r.append(String.format("Order #%d  %s  [%s]%nCustomer: %s%n",
                id, getType(), status, customer.getName()));
        for (OrderItem i : items)
            r.append(String.format("%-18s %3d x %7.2f = %8.2f%n", i.getItem().getName(),
                    i.getQuantity(), i.getUnitPrice(), i.getTotal()));
        r.append(String.format("Subtotal: Rs.%.2f%nTax (%.1f%%): Rs.%.2f%n%s: Rs.%.2f%nTOTAL: Rs.%.2f%n",
                getSubtotal(), taxPercent, getTax(), getChargeLabel(), getExtraCharge(), getTotal()));
        r.append("Payment: ").append(isPaid() ? paymentNote : "PENDING");
        return r.append("\n===================================").toString();
    }
}

class DineInOrder extends Order {
    private final double servicePercent;

    public DineInOrder(int id, Customer c, double tax, double servicePercent) {
        super(id, c, tax);
        this.servicePercent = servicePercent;
    }
    @Override public double getExtraCharge() { return round(getSubtotal() * servicePercent / 100); }
    @Override public String getChargeLabel() { return "Service charge (" + servicePercent + "%)"; }
    @Override public String getType() { return "DINE-IN"; }
}

class TakeawayOrder extends Order {
    public TakeawayOrder(int id, Customer c, double tax) { super(id, c, tax); }

    @Override public double getExtraCharge() {
        return getItems().stream()
                .mapToDouble(i -> i.getItem().getPackingCharge() * i.getQuantity()).sum();
    }
    @Override public String getChargeLabel() { return "Packing charge"; }
    @Override public String getType() { return "TAKEAWAY"; }
}

interface Payable {
    // Settles the amount and returns a note for the receipt
    String pay(double amount);
}

class CashPayment implements Payable {
    private final double tendered;

    public CashPayment(double tendered) { this.tendered = tendered; }

    @Override public String pay(double amount) {
        if (!Double.isFinite(tendered) || tendered < amount)
            throw new OrderException(String.format("Insufficient cash. Amount due: Rs.%.2f", amount));
        return String.format("CASH Rs.%.2f, change Rs.%.2f", tendered, tendered - amount);
    }
}

// Simulation only: no UPI ID or PIN is collected
class UpiPayment implements Payable {
    @Override public String pay(double amount) {
        return String.format("UPI (simulated) Rs.%.2f", amount);
    }
}

// Service layer: menu, orders and rates
class Restaurant {
    private final Map<Integer, MenuItem> menu = new LinkedHashMap<>();
    private final Map<Integer, Order> orders = new LinkedHashMap<>();
    private double taxPercent = 5, servicePercent = 10;
    private int nextOrderId = 1001;

    public void addMenuItem(MenuItem item) {
        if (menu.putIfAbsent(item.getId(), item) != null)
            throw new OrderException("Item ID " + item.getId() + " already exists.");
    }

    public MenuItem findItem(int id) {
        MenuItem item = menu.get(id);
        if (item == null) throw new OrderException("No menu item with ID " + id);
        return item;
    }

    public List<MenuItem> search(String text) {
        String key = text.trim().toLowerCase();
        return menu.values().stream().filter(MenuItem::isAvailable)
                .filter(i -> i.getName().toLowerCase().contains(key)
                        || i.getCategory().name().toLowerCase().contains(key))
                .collect(Collectors.toList());
    }

    public Collection<MenuItem> getMenu() { return menu.values(); }

    public void setRates(double tax, double service) {
        if (!(tax >= 0 && tax <= 100 && service >= 0 && service <= 100))
            throw new OrderException("Rates must be from 0 to 100.");
        taxPercent = tax;
        servicePercent = service;
    }

    public String getRates() {
        return "Tax " + taxPercent + "%, dine-in service " + servicePercent + "%";
    }

    // The order is stored only when place() is called
    public Order newOrder(String customerName, boolean takeaway) {
        Customer c = new Customer(customerName);
        return takeaway ? new TakeawayOrder(nextOrderId, c, taxPercent)
                        : new DineInOrder(nextOrderId, c, taxPercent, servicePercent);
    }

    public void place(Order order) {
        if (order.getItems().isEmpty()) throw new OrderException("Order has no items.");
        orders.put(order.getId(), order);
        nextOrderId++;
    }

    public Order findOrder(int id) {
        Order o = orders.get(id);
        if (o == null) throw new OrderException("No order with ID " + id);
        return o;
    }

    public Collection<Order> getOrders() { return orders.values(); }

    public void loadSampleData() {
        addMenuItem(new FoodItem(1, "Paneer Butter Masala", Category.VEG, 220));
        addMenuItem(new FoodItem(2, "Chicken Biryani", Category.NON_VEG, 260));
        addMenuItem(new Beverage(3, "Filter Coffee", 40));
        addMenuItem(new Dessert(4, "Gulab Jamun", 80));
        addMenuItem(new FoodItem(5, "Fish Fry", Category.NON_VEG, 240));
        findItem(5).setAvailable(false);
    }
}
