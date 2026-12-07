package soccer;

import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Properties;

<<<<<<< HEAD
import soccer.model.Cashier;
import soccer.model.Cashier;
=======
import soccer.model.League;

>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
public class DB {
	private Connection conn = null;
	private static DB db = new DB();

	private DB() {
		try (InputStream input = new FileInputStream("config.properties")) {
			Properties prop = new Properties();

			// load a properties file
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

<<<<<<< HEAD
		public static ArrayList<Cashier> loadCashiers() {
		ArrayList<Cashier> list = new ArrayList<>();
		String query = "select cashier_id, name, is_minor, max_weekly_hours from cashier order by name";

		try (PreparedStatement stmt = db.conn.prepareStatement(query);
				ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				list.add(new Cashier(rs.getInt("cashier_id"), rs.getString("name"),
						rs.getBoolean("is_minor"), rs.getDouble("max_weekly_hours")));
			}
=======
	/** Returns an array list of the leagues in the database. */
	public static ArrayList<League> loadLeagues() {
		ArrayList<League> list = new ArrayList<>();
		String queryString = " select league.league_id, league_name, count(team.league_id)  as teams_count " +
				" from league  " +
				" left join team on league.league_id = team.league_id " +
				" group by league.league_id, league_name " +
				" order by league_name ";

		try (
				PreparedStatement queryStmt = db.conn.prepareStatement(queryString);
				ResultSet rs = queryStmt.executeQuery();) {

			while (rs.next()) {
				int leagueId = rs.getInt("league_id");
				String leagueName = rs.getString("league_name");

				boolean hasTeams = false;
				if (rs.getInt("teams_count") > 0) {
					hasTeams = true;
				}

				League league = new League(leagueId, leagueName, hasTeams);

				list.add(league);
			}

>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
<<<<<<< HEAD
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
=======

		return list;
	}

	/** Loads a single league given an id. */
	public static League loadLeague(int leagueId) {
		String queryString = " select league.league_id, league_name " +
				" from league  " +
				" where league_id = ? ";

		try (
				PreparedStatement queryStmt = db.conn.prepareStatement(queryString)) {
			queryStmt.setInt(1, leagueId);

			try (ResultSet rs = queryStmt.executeQuery()) {

				if (rs.next()) {
					String leagueName = rs.getString("league_name");

					return new League(leagueId, leagueName, false);
>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
				}
			}
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
<<<<<<< HEAD
		return null;
	}

	public static void insertCashier(String name, boolean isMinor, double maxWeeklyHours) {
		String query = "insert into cashier(name, is_minor, max_weekly_hours) values (?, ?, ?)";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setString(1, name);
			stmt.setBoolean(2, isMinor);
			stmt.setDouble(3, maxWeeklyHours);
			stmt.executeUpdate();
=======

		return null;
	}

	/** Adds a new league to the database. */
	public static void insertLeague(String leagueName) {
		String query = "insert into league(league_name) values (?)";

		try (PreparedStatement insertStmt = db.conn.prepareStatement(query)) {

			insertStmt.setString(1, leagueName);
			insertStmt.executeUpdate();
>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

<<<<<<< HEAD
	public static void updateCashier(Cashier c) {
		String query = "update cashier set name = ?, is_minor = ?, max_weekly_hours = ? where cashier_id = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setString(1, c.getName());
			stmt.setBoolean(2, c.isMinor());
			stmt.setDouble(3, c.getMaxWeeklyHours());
			stmt.setInt(4, c.getCashierId());
			stmt.executeUpdate();
=======
	/** Updates the name of a league in the database. */
	public static void updateLeague(League league) {
		String query = "update league set league_name = ? where league_id = ?";

		try (PreparedStatement updateStmt = db.conn.prepareStatement(query)) {

			updateStmt.setString(1, league.getLeagueName());
			updateStmt.setInt(2, league.getLeagueId());

			updateStmt.executeUpdate();
>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

<<<<<<< HEAD
	public static void deleteCashier(int cashierId) {
		String query = "delete from cashier where cashier_id = ?";

		try (PreparedStatement stmt = db.conn.prepareStatement(query)) {
			stmt.setInt(1, cashierId);
			stmt.executeUpdate();
=======
	/** Deletes the given league from the database. */
	public static void deleteLeague(int leagueId) {
		String query = "delete from league where league_id = ?";

		try (PreparedStatement updateStmt = db.conn.prepareStatement(query)) {

			updateStmt.setInt(1, leagueId);
			updateStmt.executeUpdate();
>>>>>>> 7777a54503108aac1c82d60d0c6813af423391f5
		} catch (Exception ex) {
			System.err.println(ex);
			ex.printStackTrace(System.err);
		}
	}

}
