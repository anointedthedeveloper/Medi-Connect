package application;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;

// Every database call in the app goes through this class.
// All queries use PreparedStatement with ? placeholders, so whatever a user types can never change the SQL.
public class DB {

    // Default: XAMPP MySQL on this computer, user root, no password, database "mediconnect".
    // For another server (e.g. a hosted MySQL), put a db.properties file in the project folder:
    // url, user, password, database, and optional params such as sslMode=REQUIRED.
    static String url = "jdbc:mysql://127.0.0.1:3306/", user = "root", password = "", name = "mediconnect", params = "";

    static {
        try (InputStream in = new FileInputStream("db.properties")) {
            Properties p = new Properties();
            p.load(in);
            url = p.getProperty("url", url);
            user = p.getProperty("user", user);
            password = p.getProperty("password", password);
            name = p.getProperty("database", name).trim();
            params = p.getProperty("params", params).trim();
            if (!url.endsWith("/")) url += "/";
        } catch (IOException ignored) { }   // no file: keep the defaults
    }

    // The rows of a SELECT: the column names, then each row as an array of text
    record Result(String[] columns, List<String[]> rows) { }

    static Connection connect() throws SQLException {
        return DriverManager.getConnection(address(name), user, password);
    }

    // The JDBC address of a database on the server ("" = the server itself), with any extra params
    static String address(String database) {
        return url + database + (params.isEmpty() ? "" : "?" + params);
    }

    // Creates the database and tables when missing. Sample records are added only the very first time.
    static void setup() throws Exception {
        // On XAMPP the app makes the database itself. A hosted MySQL usually gives you one ready-made
        // and no right to create more, so a refusal here is fine: we just use the one that exists.
        try (Connection c = DriverManager.getConnection(address(""), user, password); Statement st = c.createStatement()) {
            st.execute("CREATE DATABASE IF NOT EXISTS `" + name.replace("`", "") + "`");
        } catch (SQLException ignored) { }

        try (Connection c = connect(); Statement st = c.createStatement()) {
            boolean firstRun = !exists(st, "TABLES", "Staff", null);
            runScript(st, "schema.sql");
            // Databases made by an older version have no Role column yet
            if (!exists(st, "COLUMNS", "Staff", "Role"))
                st.execute("ALTER TABLE Staff ADD COLUMN Role VARCHAR(20) NOT NULL DEFAULT 'Receptionist'");
            st.execute("UPDATE Staff SET Role = 'Administrator' WHERE StaffID = 'S001'");
            if (firstRun) runScript(st, "sample.sql");
        }
    }

    // Is there a table (or a column in it) in this database?
    static boolean exists(Statement st, String view, String table, String column) throws SQLException {
        String sql = "SELECT 1 FROM information_schema." + view + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "'"
                + (column == null ? "" : " AND COLUMN_NAME = '" + column + "'");
        try (ResultSet rs = st.executeQuery(sql)) { return rs.next(); }
    }

    static void runScript(Statement st, String file) throws Exception {
        try (InputStream in = DB.class.getResourceAsStream(file)) {
            if (in == null) throw new FileNotFoundException(file + " is missing from src/application");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^\\s*--.*$", "");
            for (String s : sql.split(";")) if (!s.isBlank()) st.execute(s.trim());
        }
    }

    static Result query(String sql, Object... args) throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = prepare(c, sql, args); ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData md = rs.getMetaData();
            String[] columns = new String[md.getColumnCount()];
            for (int i = 0; i < columns.length; i++) columns[i] = md.getColumnLabel(i + 1);
            List<String[]> rows = new ArrayList<>();
            while (rs.next()) {
                String[] row = new String[columns.length];
                for (int i = 0; i < row.length; i++) row[i] = rs.getString(i + 1);
                rows.add(row);
            }
            return new Result(columns, rows);
        }
    }

    // First cell of the first row, or null when there is none
    static String value(String sql, Object... args) throws SQLException {
        List<String[]> rows = query(sql, args).rows();
        return rows.isEmpty() ? null : rows.get(0)[0];
    }

    // INSERT, UPDATE or DELETE. Returns how many rows changed.
    static int update(String sql, Object... args) throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = prepare(c, sql, args)) {
            return ps.executeUpdate();
        }
    }

    // INSERT into a table with an AUTO_INCREMENT key. Returns the new key.
    static long insert(String sql, Object... args) throws SQLException {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            fill(ps, args);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        }
    }

    static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        fill(ps, args);
        return ps;
    }

    static void fill(PreparedStatement ps, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
    }

    // Next ID like D001, D002 ... (letter + 3 digits, to fit VARCHAR(4))
    static String nextId(String table, String column, String prefix) throws SQLException {
        String max = value("SELECT MAX(CAST(SUBSTRING(" + column + ", 2) AS UNSIGNED)) FROM " + table);
        int next = max == null ? 1 : Integer.parseInt(max) + 1;
        if (next > 999) throw new SQLException("No IDs left: " + table + " IDs stop at " + prefix + "999.");
        return prefix + String.format("%03d", next);
    }

    // Passwords are stored as a SHA-256 hash of "staffId:password", never as plain text
    static String hash(String staffId, String password) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest((staffId + ":" + password).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
