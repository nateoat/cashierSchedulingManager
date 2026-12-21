package soccer.model;

import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Properties;

import soccer.model.Cashier;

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
			String db = prop.getProperty("db.instance");

			conn = DriverManager.getConnection("jdbc:mysql://" + serverName + ":" + port + "/" + db, connectionProps);

			System.out.println("Connected to database");
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

	public static ArrayList<Cashier> loadCashiers() {
		ArrayList<Cashier> list = new ArrayList<>();
		String query = "select cashier_id, name, is_minor, max_weekly_hours from cashier order by name";

		try (PreparedStatement stmt = db.conn.prepareStatement(query);
				ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				list.add(new Cashier(rs.getInt("cashier_id"), rs.getString("name"),
						rs.getBoolean("is_minor"), rs.getDouble("max_weekly_hours")));
			}
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
		return list;
	}

	public static Cashier loadCashier(int cashierId) {
		String query = "select cashier_id, name, is_minor, max_weekly_hours from cashier where cashier_id = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setInt(1, cashierId);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return new Cashier(cashierId, rs.getString("name"),
							rs.getBoolean("is_minor"), rs.getDouble("max_weekly_hours"));
				}
			}
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
		return null;
	}

	/** True if a cashier with this name is already in the table. */
	public static boolean cashierExists(String name) {
		String query = "select count(*) from cashier where name = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setString(1, name);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return rs.getInt(1) > 0;
				}
			}
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
		return false;
	}

	public static void insertCashier(String name, boolean isMinor, double maxWeeklyHours) {
		String query = "insert into cashier(name, is_minor, max_weekly_hours) values (?, ?, ?)";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setString(1, name);
			stmt.setBoolean(2, isMinor);
			stmt.setDouble(3, maxWeeklyHours);
			stmt.executeUpdate();
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

	public static void updateCashier(Cashier c) {
		String query = "update cashier set name = ?, is_minor = ?, max_weekly_hours = ? where cashier_id = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setString(1, c.getName());
			stmt.setBoolean(2, c.isMinor());
			stmt.setDouble(3, c.getMaxWeeklyHours());
			stmt.setInt(4, c.getCashierId());
			stmt.executeUpdate();
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

	public static void deleteCashier(int cashierId) {
		String query = "delete from cashier where cashier_id = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setInt(1, cashierId);
			stmt.executeUpdate();
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}
}