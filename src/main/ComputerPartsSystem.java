package main;

import config.config;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public class ComputerPartsSystem {

    private static final Scanner sc = new Scanner(System.in);

    // --- Password Hashing using SHA-256 ---
    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashedBytes = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashedBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            System.out.println("Error hashing password: " + e.getMessage());
            return null;
        }
    }

    // --- Input Validation ---
    public static String getLettersOnly(String prompt) {
        String input;
        do {
            System.out.print(prompt);
            input = sc.nextLine().trim();
            if (!Pattern.matches("[a-zA-Z ]+", input)) {
                System.out.println("❌ Letters only!");
                input = null;
            }
        } while (input == null);
        return input;
    }

    // Safely get integer input
public static int getInt(String prompt) {
    int val;
    while (true) {
        System.out.print(prompt);
        String line = sc.nextLine().trim();  // always read as line
        try {
            val = Integer.parseInt(line);
            return val;
        } catch (NumberFormatException e) {
            System.out.println("❌ Enter numbers only!");
        }
    }
}

// Safely get double input
public static double getDouble(String prompt) {
    double val;
    while (true) {
        System.out.print(prompt);
        String line = sc.nextLine().trim();  // always read as line
        try {
            val = Double.parseDouble(line);
            return val;
        } catch (NumberFormatException e) {
            System.out.println("❌ Enter valid number!");
        }
    }
}


    // --- Registration ---
    public static void register(config con) {
        System.out.println("\n--- REGISTER ---");
        String name = getLettersOnly("Enter Full Name: ");
        System.out.print("Enter Email: ");
        String email = sc.nextLine();

        List<Map<String, Object>> check = con.fetchRecords("SELECT * FROM tbl_user WHERE u_email = ?", email);
        if (!check.isEmpty()) {
            System.out.println("❌ Email already registered!");
            return;
        }

        System.out.println("Role Options: 1-Manager, 2-Staff, 3-Customer");

int roleNum;
while (true) {
    roleNum = getInt("Enter Role: ");
    if (roleNum >= 1 && roleNum <= 3) {
        break;
    }
    System.out.println("❌ Invalid role! Please enter 1, 2, or 3.");
}

String[] roles = {"", "Manager", "Staff", "Customer"};
String role = roles[roleNum];


        System.out.print("Enter Password: ");
        String pass = sc.nextLine();
        String hashedPass = hashPassword(pass);

        String status;
        if (role.equals("Manager") || role.equals("Staff")) {
            status = "Pending"; // Requires approval
        } else {
            status = "Approved"; // Customers auto-approved
        }

        con.addRecord(
            "INSERT INTO tbl_user (u_name, u_email, u_pass, u_role, u_status, u_balance) VALUES (?, ?, ?, ?, ?, ?)",
            name, email, hashedPass, role, status, 1000.00
        );

        System.out.println("✅ Registration Successful! Status: " + status);
        switch (role) {
            case "Manager":
                System.out.println("⏳ Manager account pending approval from SuperAdmin.");
                break;
            case "Staff":
                System.out.println("⏳ Staff account pending approval from a Manager.");
                break;
            case "Customer":
                System.out.println("🛒 Customer account active. You can now log in and start buying parts!");
                break;
        }
    }

    // --- Login ---
    public static Map<String, Object> login(config con) {
        int attempts = 3;
        while (attempts > 0) {
            System.out.println("\n--- LOGIN ---");
            System.out.print("Email: ");
            String email = sc.nextLine();
            System.out.print("Password: ");
            String pass = sc.nextLine();

            String hashedPass = hashPassword(pass);
            List<Map<String, Object>> result = con.fetchRecords(
                "SELECT * FROM tbl_user WHERE u_email = ? AND u_pass = ?", email, hashedPass
            );

            if (!result.isEmpty()) {
                Map<String, Object> user = result.get(0);
                String uStatus = user.get("u_status").toString();
                if (uStatus.equalsIgnoreCase("Rejected")) {
                    System.out.println("❌ Your account was rejected.");
                    return null;
                } else if (uStatus.equalsIgnoreCase("Pending")) {
                    System.out.println("⏳ Account pending approval. Please wait for the proper approver.");
                    return null;
                } else {
                    System.out.println("✅ Login successful! Welcome, " + user.get("u_name"));
                    return user;
                }
            }
            attempts--;
            System.out.println("❌ Invalid credentials. Attempts left: " + attempts);
        }
        System.out.println("🚫 Too many failed attempts. Exiting...");
        return null;
    }

    // --- SuperAdmin Functions ---
    public static void approveManagers(config con) {
    System.out.println("\n--- PENDING MANAGERS ---");
    con.viewRecords(
        "SELECT u_id, u_name, u_email, u_status FROM tbl_user WHERE u_role='Manager' AND u_status='Pending'",
        new String[]{"ID", "Name", "Email", "Status"},
        new String[]{"u_id", "u_name", "u_email", "u_status"}
    );

    int id;
    while (true) {
        id = getInt("Enter Manager ID to Approve/Reject (0 to cancel): ");
        if (id == 0) return;

        // Check if ID exists and is pending manager
        List<Map<String, Object>> check = con.fetchRecords(
            "SELECT * FROM tbl_user WHERE u_id=? AND u_role='Manager' AND u_status='Pending'",
            id
        );

        if (!check.isEmpty()) {
            break; // VALID ID
        }

        System.out.println("❌ Invalid ID! No pending manager found with that ID.");
    }

    int action;
    do {
        System.out.println("\nChoose Action: 1. Approve  2. Reject");
        action = getInt("Enter choice: ");
    } while (action < 1 || action > 2);

    String status = (action == 1) ? "Approved" : "Rejected";
    con.updateRecord("UPDATE tbl_user SET u_status=? WHERE u_id=?", status, id);

    System.out.println("✅ Manager has been " + status + ".");
}


    // --- Manager Functions ---
   public static void approveStaff(config con) {
    System.out.println("\n--- PENDING STAFF ---");

    List<Map<String, Object>> pendingStaff = con.fetchRecords(
        "SELECT u_id, u_name, u_email, u_status FROM tbl_user WHERE u_role='Staff' AND u_status='Pending'"
    );

    if (pendingStaff.isEmpty()) {
        System.out.println("✅ No pending staff at the moment.");
        return;
    }

    con.viewRecords(
        "SELECT u_id, u_name, u_email, u_status FROM tbl_user WHERE u_role='Staff' AND u_status='Pending'",
        new String[]{"ID", "Name", "Email", "Status"},
        new String[]{"u_id", "u_name", "u_email", "u_status"}
    );

    int id;
    while (true) {
        id = getInt("Enter Staff ID to Approve/Reject (0 to cancel): ");
        if (id == 0) return; // allow cancel

        // Check if ID exists and is pending
        List<Map<String, Object>> check = con.fetchRecords(
            "SELECT * FROM tbl_user WHERE u_id=? AND u_role='Staff' AND u_status='Pending'",
            id
        );

        if (!check.isEmpty()) {
            break; // valid ID
        }

        System.out.println("❌ Invalid ID! No pending staff found with that ID. Try again.");
    }

    int action;
    do {
        System.out.println("\nChoose Action: 1. Approve  2. Reject");
        action = getInt("Enter choice: ");
    } while (action < 1 || action > 2);

    String status = (action == 1) ? "Approved" : "Rejected";
    con.updateRecord("UPDATE tbl_user SET u_status=? WHERE u_id=?", status, id);

    System.out.println("✅ Staff has been " + status + ".");
}


    public static void manageParts(config con) {
        int choice;
        do {
            System.out.println("\n--- MANAGE COMPUTER PARTS ---");
            System.out.println("1. Add Part  2. Update Part  3. Delete Part  4. View All Parts  5. Exit");
            choice = getInt("Choose: ");

            switch (choice) {
                case 1:
                    String brand = getLettersOnly("Brand: ");
                    String category = getLettersOnly("Category: ");
                    String name = getLettersOnly("Part Name: ");
                    int qty = getInt("Quantity: ");
                    double price = getDouble("Price: ");
                    con.addRecord("INSERT INTO tbl_computer_parts (p_brand, p_category, p_name, p_quantity, p_price) VALUES (?, ?, ?, ?, ?)",
                            brand, category, name, qty, price);
                    System.out.println("✅ Part Added.");
                    break;
                case 2: // Update Part
    con.viewRecords("SELECT * FROM tbl_computer_parts",
            new String[]{"ID","Brand","Category","Name","Qty","Price"},
            new String[]{"p_id","p_brand","p_category","p_name","p_quantity","p_price"});

    int id;
    while (true) {
        id = getInt("Enter Part ID to Update (0 to cancel): ");
        if (id == 0) return; // cancel update

        // Check if part exists
        List<Map<String,Object>> partCheck = con.fetchRecords(
            "SELECT * FROM tbl_computer_parts WHERE p_id=?", id
        );

        if (!partCheck.isEmpty()) {
            break; // valid ID
        }
        System.out.println("❌ Invalid Part ID! Try again.");
    }

    int newQty = getInt("New Quantity: ");
    double newPrice = getDouble("New Price: ");
    con.updateRecord("UPDATE tbl_computer_parts SET p_quantity=?, p_price=? WHERE p_id=?", newQty, newPrice, id);
    System.out.println("✅ Part Updated.");
    break;


                case 3: // Delete Part
    con.viewRecords("SELECT * FROM tbl_computer_parts",
            new String[]{"ID","Brand","Category","Name","Qty","Price"},
            new String[]{"p_id","p_brand","p_category","p_name","p_quantity","p_price"});

    int delId;
    while (true) {
        delId = getInt("Enter Part ID to Delete (0 to cancel): ");
        if (delId == 0) break; // cancel deletion

        List<Map<String,Object>> partCheck = con.fetchRecords(
            "SELECT * FROM tbl_computer_parts WHERE p_id=?", delId
        );

        if (!partCheck.isEmpty()) {
            con.updateRecord("DELETE FROM tbl_computer_parts WHERE p_id=?", delId);
            System.out.println("✅ Part Deleted.");
            break;
        }

        System.out.println("❌ Invalid Part ID! Try again.");
    }
    break;

                case 4:
                    con.viewRecords("SELECT * FROM tbl_computer_parts",
                            new String[]{"ID","Brand","Category","Name","Qty","Price"},
                            new String[]{"p_id","p_brand","p_category","p_name","p_quantity","p_price"});
                    break;
            }
        } while (choice != 5);
    }

    // --- Staff Functions ---
// --- Staff Functions ---
public static void handleTransactions(config con, Map<String,Object> staffUser) {
    if (!staffUser.get("u_status").toString().equalsIgnoreCase("Approved")) {
        System.out.println("⏳ Your Staff account is not yet approved by a Manager.");
        return;
    }

    System.out.println("\n--- TRANSACTIONS (Sell to Customer) ---");

    // 1️⃣ Choose Customer
    List<Map<String,Object>> customers = con.fetchRecords(
        "SELECT u_id, u_name, u_status FROM tbl_user WHERE u_role='Customer' AND u_status='Approved'"
    );

    if (customers.isEmpty()) {
        System.out.println("❌ No approved customers found. Cannot proceed.");
        return;
    }

    System.out.println("Approved Customers:");
    for (Map<String,Object> c : customers) {
        System.out.println("ID: " + c.get("u_id") + " | Name: " + c.get("u_name"));
    }

    int custId;
    while (true) {
        custId = getInt("Enter Customer ID to sell to (0 to cancel): ");
        if (custId == 0) return;

        boolean exists = false;
        for (Map<String,Object> c : customers) {
            if (Integer.parseInt(c.get("u_id").toString()) == custId) {
                exists = true;
                break;
            }
        }

        if (exists) break;
        System.out.println("❌ Invalid Customer ID! Try again.");
    }

    // 2️⃣ Choose Part
    con.viewRecords("SELECT * FROM tbl_computer_parts",
            new String[]{"ID","Brand","Category","Name","Qty","Price"},
            new String[]{"p_id","p_brand","p_category","p_name","p_quantity","p_price"});

    int partId;
    Map<String,Object> part;
    while (true) {
        partId = getInt("Enter Part ID to Sell: ");
        List<Map<String,Object>> partList = con.fetchRecords(
            "SELECT * FROM tbl_computer_parts WHERE p_id=?", partId
        );
        if (!partList.isEmpty()) {
            part = partList.get(0);
            break;
        }
        System.out.println("❌ Invalid Part ID! Try again.");
    }

    // 3️⃣ Enter Quantity
    int stock = Integer.parseInt(part.get("p_quantity").toString());
    double price = Double.parseDouble(part.get("p_price").toString());
    int qty;
    while (true) {
        qty = getInt("Enter Quantity: ");
        if (qty <= 0) System.out.println("❌ Quantity must be at least 1.");
        else if (qty > stock) System.out.println("❌ Not enough stock. Available: " + stock);
        else break;
    }

    double total = qty * price;
    System.out.println("Total Price: ₱" + total);

    // 4️⃣ Confirm Sale
    System.out.println("\nConfirm Sale:");
    System.out.println("Customer ID: " + custId);
    System.out.println("Part: " + part.get("p_name"));
    System.out.println("Quantity: " + qty + " @ ₱" + price);
    System.out.println("Total: ₱" + total);
    int confirm;
    do {
        System.out.println("1. Confirm  2. Cancel");
        confirm = getInt("Choose: ");
    } while (confirm != 1 && confirm != 2);

    if (confirm == 2) {
        System.out.println("❌ Transaction cancelled.");
        return;
    }

    // 5️⃣ Enter Cash from Customer
    double cash;
    while (true) {
        cash = getDouble("Enter Cash Amount from Customer: ₱");
        if (cash < total) System.out.println("❌ Insufficient cash! Required: ₱" + total);
        else break;
    }

    double change = cash - total;

    // 6️⃣ Update stock
    con.updateRecord("UPDATE tbl_computer_parts SET p_quantity=? WHERE p_id=?",
            stock - qty, partId);

    // 7️⃣ Insert transaction record
    con.addRecord(
        "INSERT INTO tbl_transaction (u_id, p_id, quantity, total_price, cash_given, cash_change, t_date) VALUES (?,?,?,?,?,?,?)",
        custId, partId, qty, total, cash, change,
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
    );

    System.out.println("✅ Transaction Completed!");
    System.out.println("Customer ID: " + custId);
    System.out.println("💵 Cash: ₱" + cash);
    System.out.println("🔄 Change: ₱" + change);
}


public static void fireStaff(config con) {
    while (true) {
        System.out.println("\n--- APPROVED STAFF ---");
        con.viewRecords(
            "SELECT u_id, u_name, u_email, u_status FROM tbl_user WHERE u_role='Staff' AND u_status='Approved'",
            new String[]{"ID", "Name", "Email", "Status"},
            new String[]{"u_id", "u_name", "u_email", "u_status"}
        );

        int id = getInt("Enter Staff ID to FIRE (0 to cancel): ");
        if (id == 0) return;

        List<Map<String,Object>> staff = con.fetchRecords(
            "SELECT * FROM tbl_user WHERE u_id=? AND u_role='Staff'",
            id
        );

        if (staff.isEmpty()) {
            System.out.println("❌ Staff ID does not exist. Try again.");
            continue;
        }

        String status = staff.get(0).get("u_status").toString();

        if (!status.equalsIgnoreCase("Approved")) {
            System.out.println("❌ Only APPROVED staff can be fired. Try again.");
            continue;
        }

        System.out.println("\nAre you sure you want to fire this Staff?");
        System.out.println("1. YES  2. NO");
        int confirm = getInt("Choose: ");

        if (confirm == 2) {
            System.out.println("❌ Cancelled.");
            return;
        } else if (confirm == 1) {
            con.updateRecord("UPDATE tbl_user SET u_status='Fired' WHERE u_id=?", id);
            System.out.println("🔥 Staff has been FIRED.");
            return;
        } else {
            System.out.println("❌ Invalid option. Try again.");
        }
    }
}

public static void fireManager(config con) {
    while (true) {
        System.out.println("\n--- APPROVED MANAGERS ---");
        con.viewRecords(
            "SELECT u_id, u_name, u_email, u_status FROM tbl_user WHERE u_role='Manager' AND u_status='Approved'",
            new String[]{"ID", "Name", "Email", "Status"},
            new String[]{"u_id", "u_name", "u_email", "u_status"}
        );

        int id = getInt("Enter Manager ID to FIRE (0 to cancel): ");
        if (id == 0) return;

        // Check if ID exists
        List<Map<String,Object>> manager = con.fetchRecords(
            "SELECT * FROM tbl_user WHERE u_id=? AND u_role='Manager'",
            id
        );

        if (manager.isEmpty()) {
            System.out.println("❌ Manager ID does not exist. Try again.");
            continue; // REPEAT LOOP
        }

        String status = manager.get(0).get("u_status").toString();

        if (!status.equalsIgnoreCase("Approved")) {
            System.out.println("❌ Only APPROVED managers can be fired. Try again.");
            continue; // REPEAT LOOP
        }

        System.out.println("\nAre you sure you want to fire this Manager?");
        System.out.println("1. YES  2. NO");
        int confirm = getInt("Choose: ");

        if (confirm == 2) {
            System.out.println("❌ Cancelled.");
            return;
        } else if (confirm == 1) {
            con.updateRecord("UPDATE tbl_user SET u_status='Fired' WHERE u_id=?", id);
            System.out.println("🔥 Manager has been FIRED.");
            return;
        } else {
            System.out.println("❌ Invalid option. Try again.");
        }
    }
}
public static void resignUser(config con, Map<String,Object> loggedInUser) {
    Scanner sc = new Scanner(System.in);
    System.out.println("\nYou are logged in as: " + loggedInUser.get("u_role") + " (" + loggedInUser.get("u_name") + ")");
    System.out.println("ID: " + loggedInUser.get("u_id"));

    int confirm;
    while (true) {
        System.out.println("\nAre you sure you want to resign?");
        System.out.println("1 - Yes");
        System.out.println("2 - No");
        System.out.print("Enter choice: ");

        String c = sc.nextLine().trim();
        if (c.equals("1") || c.equals("2")) {
            confirm = Integer.parseInt(c);
            break;
        }
        System.out.println("❌ Invalid choice! Enter 1 or 2.");
    }

    if (confirm == 1) {
        con.updateRecord("DELETE FROM tbl_user WHERE u_id=?", loggedInUser.get("u_id"));
        System.out.println("✔️ Your account has been successfully removed.");
        System.out.println("✔️ You have resigned from the system.");
        System.exit(0);  // exit after resigning
    } else {
        System.out.println("❌ Resignation cancelled.");
    }
}




    // --- MAIN ---
    public static void main(String[] args) {
        config con = new config();
        con.connectDB();

        // --- AUTO-CREATE SUPERADMIN ---
        List<Map<String,Object>> superadmin = con.fetchRecords(
            "SELECT * FROM tbl_user WHERE u_role='SuperAdmin'");
        if(superadmin.isEmpty()){
            con.addRecord(
                "INSERT INTO tbl_user(u_name,u_email,u_pass,u_role,u_status,u_balance) VALUES(?,?,?,?,?,?)",
                "System Admin",
                "superadmin@gmail.com",
                hashPassword("admin123"),
                "SuperAdmin",
                "Approved",
                0
            );
            System.out.println("✅ SuperAdmin account created with email: superadmin@gmail.com / password: admin123");
        }

        // --- MAIN MENU LOOP ---
        while(true){
            System.out.println("\n===== COMPUTER PARTS SELLING SYSTEM =====");
            System.out.println("1. Register");
            System.out.println("2. Login");
            System.out.println("3. Exit");
            int opt = getInt("Choose: ");

            switch(opt){
                case 1:
                    register(con);
                    break;
                case 2:
                    Map<String,Object> user = login(con);
                    if(user==null) break;

                    String role = user.get("u_role").toString();
                    switch(role){
                        case "SuperAdmin":
                            int saOpt;
do {
    System.out.println("\n--- SUPERADMIN MENU ---");
    System.out.println("1. Approve Managers");
    System.out.println("2. Fire Managers");      // <-- NEW OPTION
    System.out.println("3. Logout");

    saOpt = getInt("Choose: ");

    if (saOpt == 1) approveManagers(con);
    else if (saOpt == 2) fireManager(con);       // <-- CALL NEW METHOD

} while (saOpt != 3);

break;
                        case "Manager":
                            if(!user.get("u_status").toString().equalsIgnoreCase("Approved")){
                                System.out.println("⏳ Your Manager account is not yet approved by SuperAdmin.");
                                break;
                            }
int mOpt;
do {
    System.out.println("\n--- MANAGER MENU ---");
    System.out.println("1. Approve Staff");
    System.out.println("2. Manage Computer Parts");
    System.out.println("3. Fire Staff");   
    System.out.println("4. Logout");
    System.out.println("5. Resign");
    mOpt = getInt("Choose: ");

    if (mOpt == 1) approveStaff(con);
    else if (mOpt == 2) manageParts(con);
    else if (mOpt == 3) fireStaff(con);
    else if (mOpt == 5) {
        resignUser(con, user); // call resign method
        break;                 // exit menu after resigning
    }

} while (mOpt != 4);
break;

                        case "Staff":
                            if(!user.get("u_status").toString().equalsIgnoreCase("Approved")){
                                System.out.println("⏳ Awaiting Manager approval.");
                                break;
                            }
                            int sOpt;
do {
    System.out.println("\n--- STAFF MENU ---");
    System.out.println("1. Handle Transactions");
    System.out.println("2. Logout");
    System.out.println("3. Resign");
    sOpt = getInt("Choose: ");
    
    if(sOpt==1) handleTransactions(con,user);
    else if(sOpt==3) {
        resignUser(con, user); 
        break; // exit the menu after resigning
    }
} while(sOpt != 2);
break;

  case "Customer":
    int cOpt;
    do {
        System.out.println("\n--- CUSTOMER MENU ---");
        System.out.println("1. View Balance");
        System.out.println("2. View Transaction History");
        System.out.println("3. Logout");
        System.out.println("4. Resign");
        cOpt = getInt("Choose: ");

        if (cOpt == 1) {
            System.out.println("💰 Your Balance: ₱" + user.get("u_balance"));
        } 
        else if (cOpt == 2) {
            System.out.println("\n--- YOUR TRANSACTIONS ---");

            // Fetch customer transactions
            List<Map<String,Object>> transactions = con.fetchRecords(
                "SELECT t_id, p_id, quantity, total_price, t_date FROM tbl_transaction WHERE u_id=?", 
                user.get("u_id")
            );

            if (transactions.isEmpty()) {
                System.out.println("❌ No transactions found.");
            } else {
                // Print header
                System.out.printf("%-15s %-10s %-10s %-12s %-20s\n", 
                    "Transaction ID", "Part ID", "Quantity", "Total Price", "Date");

                // Print each transaction
                for (Map<String,Object> t : transactions) {
                    System.out.printf("%-15s %-10s %-10s %-12s %-20s\n",
                        t.get("t_id"),
                        t.get("p_id"),
                        t.get("quantity"),
                        t.get("total_price"),
                        t.get("t_date")
                    );
                }
            }
        } 
        else if (cOpt == 4) {
            resignUser(con, user); // Call resign method
        }
    } while (cOpt != 3); // Exit loop on Logout
    break;





