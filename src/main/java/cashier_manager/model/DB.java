package cashier_manager.model;

import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** All database access. Table names are lowercase (MySQL on Linux is case-sensitive). */
public class DB {
    private Connection conn = null;
    private static DB db = new DB();

    private DB() {
        try (InputStream input = new FileInputStream("config.properties")) {
            Properties prop = new Properties();
            prop.load(input);

            Properties connectionProps = new Properties();
            connectionProps.put("user", prop.getProperty("db.user"));
            connectionProps.put("password", prop.getProperty("db.password"));

            String serverName = prop.getProperty("db.host");
            String port = prop.getProperty("db.port");
            String dbName = prop.getProperty("db.instance");

            conn = DriverManager.getConnection("jdbc:mysql://" + serverName + ":" + port + "/" + dbName, connectionProps);
            System.out.println("Connected to database");
            initSchema();
        } catch (Exception ex) {
            System.err.println(ex);
            ex.printStackTrace(System.err);
        }
    }

    public static boolean isConnected() { return db.conn != null; }

    private static void err(Exception ex) {
        System.err.println(ex);
        ex.printStackTrace(System.err);
    }

    // ------------------------------------------------------------------ schema

    /** Creates any missing tables (the IA's 6 tables) and seeds the 6 shift slots. */
    private void initSchema() throws Exception {
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS cashier ("
                + "cashier_id INT AUTO_INCREMENT PRIMARY KEY,"
                + "name VARCHAR(80) NOT NULL,"
                + "email VARCHAR(120) UNIQUE,"
                + "phone VARCHAR(20),"
                + "is_minor BOOLEAN NOT NULL DEFAULT FALSE,"
                + "max_weekly_hours DECIMAL(4,1) NOT NULL DEFAULT 40,"
                + "hourly_wage DECIMAL(5,2) NOT NULL DEFAULT 15.00)");

            // If an older cashier table already exists, add the new columns to it.
            addColumnIfMissing(st, "cashier", "email", "VARCHAR(120) NULL UNIQUE");
            addColumnIfMissing(st, "cashier", "phone", "VARCHAR(20) NULL");
            addColumnIfMissing(st, "cashier", "hourly_wage", "DECIMAL(5,2) NOT NULL DEFAULT 15.00");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS shiftslot ("
                + "slot_id INT PRIMARY KEY,"
                + "label VARCHAR(12) NOT NULL,"
                + "start_time TIME NOT NULL,"
                + "end_time TIME NOT NULL,"
                + "paid_hours DECIMAL(3,1) NOT NULL)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS availability ("
                + "availability_id INT AUTO_INCREMENT PRIMARY KEY,"
                + "cashier_id INT NOT NULL,"
                + "day_of_week VARCHAR(3) NOT NULL,"
                + "slot_id INT NOT NULL,"
                + "FOREIGN KEY (cashier_id) REFERENCES cashier(cashier_id) ON DELETE CASCADE,"
                + "FOREIGN KEY (slot_id) REFERENCES shiftslot(slot_id))");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS scheduleweek ("
                + "week_id INT AUTO_INCREMENT PRIMARY KEY,"
                + "week_start_date DATE NOT NULL UNIQUE,"
                + "status ENUM('DRAFT','FINAL') NOT NULL DEFAULT 'DRAFT')");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS assignment ("
                + "assignment_id INT AUTO_INCREMENT PRIMARY KEY,"
                + "week_id INT NOT NULL,"
                + "cashier_id INT NOT NULL,"
                + "day_of_week VARCHAR(3) NOT NULL,"
                + "slot_id INT NOT NULL,"
                + "status ENUM('ASSIGNED','CALLED_OUT') NOT NULL DEFAULT 'ASSIGNED',"
                + "FOREIGN KEY (week_id) REFERENCES scheduleweek(week_id) ON DELETE CASCADE,"
                + "FOREIGN KEY (cashier_id) REFERENCES cashier(cashier_id) ON DELETE CASCADE,"
                + "FOREIGN KEY (slot_id) REFERENCES shiftslot(slot_id))");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS callout ("
                + "callout_id INT AUTO_INCREMENT PRIMARY KEY,"
                + "assignment_id INT NOT NULL,"
                + "reason VARCHAR(255),"
                + "submitted_at DATETIME NOT NULL,"
                + "replacement_cashier_id INT NULL,"
                + "FOREIGN KEY (assignment_id) REFERENCES assignment(assignment_id) ON DELETE CASCADE,"
                + "FOREIGN KEY (replacement_cashier_id) REFERENCES cashier(cashier_id) ON DELETE SET NULL)");
        }

        String seed = "INSERT IGNORE INTO shiftslot(slot_id, label, start_time, end_time, paid_hours) values (?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(seed)) {
            for (ShiftSlot s : ShiftSlot.ALL) {
                ps.setInt(1, s.slotId);
                ps.setString(2, s.label);
                ps.setTime(3, java.sql.Time.valueOf(s.start));
                ps.setTime(4, java.sql.Time.valueOf(s.end));
                ps.setDouble(5, s.paidHours);
                ps.executeUpdate();
            }
        }
    }

    private void addColumnIfMissing(Statement st, String table, String column, String definition) throws Exception {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, table, column)) {
            if (!rs.next()) st.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    // ------------------------------------------------------------------ cashiers

    private static Cashier readCashier(ResultSet rs) throws Exception {
        return new Cashier(rs.getInt("cashier_id"), rs.getString("name"), rs.getString("email"),
                rs.getString("phone"), rs.getBoolean("is_minor"),
                rs.getDouble("max_weekly_hours"), rs.getDouble("hourly_wage"));
    }

    private static final String CASHIER_COLS =
        "cashier_id, name, email, phone, is_minor, max_weekly_hours, hourly_wage";

    public static ArrayList<Cashier> loadCashiers() {
        ArrayList<Cashier> list = new ArrayList<>();
        String query = "select " + CASHIER_COLS + " from cashier order by name";
        try (PreparedStatement stmt = db.conn.prepareStatement(query);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) list.add(readCashier(rs));
        } catch (Exception ex) { err(ex); }
        return list;
    }

    public static Cashier loadCashier(int cashierId) {
        String query = "select " + CASHIER_COLS + " from cashier where cashier_id = ?";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, cashierId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return readCashier(rs);
            }
        } catch (Exception ex) { err(ex); }
        return null;
    }

    /** Manual add from the Cashier form. Returns false if it failed (e.g. duplicate email). */
    public static boolean insertCashier(String name, String email, String phone,
                                        boolean isMinor, double maxWeeklyHours, double wage) {
        String query = "insert into cashier(name, email, phone, is_minor, max_weekly_hours, hourly_wage) "
                     + "values (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setString(1, name);
            stmt.setString(2, (email == null || email.isBlank()) ? null : email.trim());
            stmt.setString(3, phone);
            stmt.setBoolean(4, isMinor);
            stmt.setDouble(5, maxWeeklyHours);
            stmt.setDouble(6, wage);
            stmt.executeUpdate();
            return true;
        } catch (Exception ex) { err(ex); return false; }
    }

    public static boolean updateCashier(Cashier c) {
        String query = "update cashier set name = ?, email = ?, phone = ?, is_minor = ?, "
                     + "max_weekly_hours = ?, hourly_wage = ? where cashier_id = ?";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setString(1, c.getName());
            stmt.setString(2, (c.getEmail() == null || c.getEmail().isBlank()) ? null : c.getEmail().trim());
            stmt.setString(3, c.getPhone());
            stmt.setBoolean(4, c.isMinor());
            stmt.setDouble(5, c.getMaxWeeklyHours());
            stmt.setDouble(6, c.getHourlyWage());
            stmt.setInt(7, c.getCashierId());
            stmt.executeUpdate();
            return true;
        } catch (Exception ex) { err(ex); return false; }
    }

    public static void deleteCashier(int cashierId) {
        String query = "delete from cashier where cashier_id = ?";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, cashierId);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); }
    }

    /** SQL Query 5: insert, or update if the email already exists. Returns the cashier id (or -1). */
    public static int upsertCashier(String name, String email, String phone, boolean isMinor, double maxHours) {
        String query = "INSERT INTO cashier (name, email, phone, is_minor, max_weekly_hours, hourly_wage) "
                     + "VALUES (?, ?, ?, ?, ?, 15.00) "
                     + "ON DUPLICATE KEY UPDATE name = VALUES(name), phone = VALUES(phone), "
                     + "is_minor = VALUES(is_minor), max_weekly_hours = VALUES(max_weekly_hours)";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setString(1, name);
            stmt.setString(2, email);
            stmt.setString(3, phone);
            stmt.setBoolean(4, isMinor);
            stmt.setDouble(5, maxHours);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); return -1; }

        try (PreparedStatement stmt = db.conn.prepareStatement("select cashier_id from cashier where email = ?")) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception ex) { err(ex); }
        return -1;
    }

    // ------------------------------------------------------------------ availability

    /** Deletes the cashier's old availability and inserts the new set of "Day|label" keys. */
    public static void replaceAvailability(int cashierId, Set<String> keys) {
        try {
            try (PreparedStatement del = db.conn.prepareStatement("delete from availability where cashier_id = ?")) {
                del.setInt(1, cashierId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = db.conn.prepareStatement(
                    "insert into availability(cashier_id, day_of_week, slot_id) values (?, ?, ?)")) {
                for (String k : keys) {
                    String[] parts = k.split("\\|");
                    ShiftSlot slot = ShiftSlot.byLabel(parts[1]);
                    if (slot == null) continue;
                    ins.setInt(1, cashierId);
                    ins.setString(2, parts[0]);
                    ins.setInt(3, slot.slotId);
                    ins.executeUpdate();
                }
            }
        } catch (Exception ex) { err(ex); }
    }

    /** cashier_id -> set of "Day|label" keys. */
    public static Map<Integer, Set<String>> loadAvailability() {
        Map<Integer, Set<String>> map = new HashMap<>();
        String query = "select a.cashier_id, a.day_of_week, s.label from availability a "
                     + "join shiftslot s on s.slot_id = a.slot_id";
        try (PreparedStatement stmt = db.conn.prepareStatement(query);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                map.computeIfAbsent(rs.getInt(1), k -> new HashSet<>())
                   .add(Scheduler.availKey(rs.getString(2), rs.getString(3)));
            }
        } catch (Exception ex) { err(ex); }
        return map;
    }

    // ------------------------------------------------------------------ weeks and assignments

    /** Finds (or creates) the schedule week for this Monday. Returns week_id, or -1. */
    public static int getOrCreateWeek(LocalDate monday) {
        try {
            try (PreparedStatement ins = db.conn.prepareStatement(
                    "insert ignore into scheduleweek(week_start_date, status) values (?, 'DRAFT')")) {
                ins.setDate(1, java.sql.Date.valueOf(monday));
                ins.executeUpdate();
            }
            try (PreparedStatement sel = db.conn.prepareStatement(
                    "select week_id from scheduleweek where week_start_date = ?")) {
                sel.setDate(1, java.sql.Date.valueOf(monday));
                try (ResultSet rs = sel.executeQuery()) {
                    if (rs.next()) return rs.getInt(1);
                }
            }
        } catch (Exception ex) { err(ex); }
        return -1;
    }

    public static boolean isFinal(int weekId) {
        try (PreparedStatement stmt = db.conn.prepareStatement("select status from scheduleweek where week_id = ?")) {
            stmt.setInt(1, weekId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return "FINAL".equals(rs.getString(1));
            }
        } catch (Exception ex) { err(ex); }
        return false;
    }

    public static void setFinal(int weekId) {
        try (PreparedStatement stmt = db.conn.prepareStatement(
                "update scheduleweek set status = 'FINAL' where week_id = ?")) {
            stmt.setInt(1, weekId);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); }
    }

    /** Deletes every assignment (and call-out) for the week. Used before regenerating. */
    public static void clearWeek(int weekId) {
        try (PreparedStatement stmt = db.conn.prepareStatement("delete from assignment where week_id = ?")) {
            stmt.setInt(1, weekId);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); }
    }

    /** Saves the grid: replaces all ASSIGNED rows for the week (CALLED_OUT rows are kept). */
    public static void saveAssignments(int weekId, Schedule sched) {
        try {
            try (PreparedStatement del = db.conn.prepareStatement(
                    "delete from assignment where week_id = ? and status = 'ASSIGNED'")) {
                del.setInt(1, weekId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = db.conn.prepareStatement(
                    "insert into assignment(week_id, cashier_id, day_of_week, slot_id, status) "
                    + "values (?, ?, ?, ?, 'ASSIGNED')")) {
                for (String d : Schedule.DAYS) {
                    for (ShiftSlot s : ShiftSlot.ALL) {
                        for (Cashier c : sched.get(d, s)) {
                            ins.setInt(1, weekId);
                            ins.setInt(2, c.getCashierId());
                            ins.setString(3, d);
                            ins.setInt(4, s.slotId);
                            ins.executeUpdate();
                        }
                    }
                }
            }
        } catch (Exception ex) { err(ex); }
    }

    public static void loadAssignments(int weekId, Schedule sched, Map<Integer, Cashier> byId) {
        String query = "select cashier_id, day_of_week, slot_id from assignment "
                     + "where week_id = ? and status = 'ASSIGNED'";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, weekId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Cashier c = byId.get(rs.getInt(1));
                    ShiftSlot s = ShiftSlot.byId(rs.getInt(3));
                    if (c != null && s != null) sched.add(rs.getString(2), s, c);
                }
            }
        } catch (Exception ex) { err(ex); }
    }

    /** SQL Query 3: cashiers over their weekly cap. */
    public static List<String> hourViolations(int weekId) {
        List<String> out = new ArrayList<>();
        String query = "SELECT c.name, SUM(ss.paid_hours) AS weekly_hours, c.max_weekly_hours "
                     + "FROM assignment a JOIN cashier c ON c.cashier_id = a.cashier_id "
                     + "JOIN shiftslot ss ON ss.slot_id = a.slot_id "
                     + "WHERE a.week_id = ? AND a.status = 'ASSIGNED' "
                     + "GROUP BY c.cashier_id, c.name, c.max_weekly_hours "
                     + "HAVING SUM(ss.paid_hours) > c.max_weekly_hours";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, weekId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next())
                    out.add(rs.getString(1) + ": over weekly cap (" + rs.getDouble(2) + " of " + rs.getDouble(3) + ")");
            }
        } catch (Exception ex) { err(ex); }
        return out;
    }

    // ------------------------------------------------------------------ call-outs

    public static int findAssignmentId(int weekId, int cashierId, String day, int slotId) {
        String query = "select assignment_id from assignment where week_id = ? and cashier_id = ? "
                     + "and day_of_week = ? and slot_id = ? and status = 'ASSIGNED'";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, weekId);
            stmt.setInt(2, cashierId);
            stmt.setString(3, day);
            stmt.setInt(4, slotId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception ex) { err(ex); }
        return -1;
    }

    public static void markCalledOut(int assignmentId) {
        try (PreparedStatement stmt = db.conn.prepareStatement(
                "update assignment set status = 'CALLED_OUT' where assignment_id = ?")) {
            stmt.setInt(1, assignmentId);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); }
    }

    public static int insertCallOut(int assignmentId, String reason, LocalDateTime submittedAt) {
        String query = "insert into callout(assignment_id, reason, submitted_at) values (?, ?, ?)";
        try (PreparedStatement stmt = db.conn.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, assignmentId);
            stmt.setString(2, reason);
            stmt.setTimestamp(3, Timestamp.valueOf(submittedAt));
            stmt.executeUpdate();
            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (Exception ex) { err(ex); }
        return -1;
    }

    public static void setReplacement(int calloutId, int cashierId) {
        try (PreparedStatement stmt = db.conn.prepareStatement(
                "update callout set replacement_cashier_id = ? where callout_id = ?")) {
            stmt.setInt(1, cashierId);
            stmt.setInt(2, calloutId);
            stmt.executeUpdate();
        } catch (Exception ex) { err(ex); }
    }

    /** SQL Query 1: cashiers who could cover a shift, least-worked first. */
    public static List<Cashier> findEligible(int weekId, String day, int slotId, double paidHours, int excludeCashierId) {
        List<Cashier> out = new ArrayList<>();
        String query = "SELECT c.cashier_id, COALESCE(SUM(ss.paid_hours), 0) AS hours_assigned "
            + "FROM cashier c "
            + "JOIN availability av ON av.cashier_id = c.cashier_id "
            + "LEFT JOIN assignment a ON a.cashier_id = c.cashier_id AND a.week_id = ? AND a.status = 'ASSIGNED' "
            + "LEFT JOIN shiftslot ss ON ss.slot_id = a.slot_id "
            + "WHERE av.day_of_week = ? AND av.slot_id = ? AND c.cashier_id <> ? "
            + "AND c.cashier_id NOT IN (SELECT cashier_id FROM assignment "
            + "     WHERE week_id = ? AND day_of_week = ? AND status = 'ASSIGNED') "
            + "GROUP BY c.cashier_id, c.max_weekly_hours "
            + "HAVING COALESCE(SUM(ss.paid_hours), 0) + ? <= c.max_weekly_hours "
            + "ORDER BY hours_assigned ASC";
        try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
            stmt.setInt(1, weekId);
            stmt.setString(2, day);
            stmt.setInt(3, slotId);
            stmt.setInt(4, excludeCashierId);
            stmt.setInt(5, weekId);
            stmt.setString(6, day);
            stmt.setDouble(7, paidHours);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Cashier c = loadCashier(rs.getInt(1));
                    if (c != null) out.add(c);
                }
            }
        } catch (Exception ex) { err(ex); }
        return out;
    }
}