package com.example.economy;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Database {

    private final Connection connection;
    private final Logger logger;

    public Database(File file, Logger logger) throws SQLException {
        this.logger = logger;
        file.getParentFile().mkdirs();
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        init();
    }

    private void init() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS balances (
                    uuid TEXT PRIMARY KEY,
                    balance REAL NOT NULL DEFAULT 0,
                    total_earned REAL NOT NULL DEFAULT 0
                )""");
            try {
                st.executeUpdate("ALTER TABLE balances ADD COLUMN total_earned REAL NOT NULL DEFAULT 0");
            } catch (SQLException ignored) {
                // колонка уже есть
            }
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS buyer_levels (
                    uuid TEXT PRIMARY KEY,
                    level INTEGER NOT NULL DEFAULT 1,
                    xp INTEGER NOT NULL DEFAULT 0
                )""");
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS daily_sales (
                    material TEXT NOT NULL,
                    date TEXT NOT NULL,
                    sold INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (material, date)
                )""");
        }
    }

    public double getBalance(UUID uuid) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT balance FROM balances WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble("balance");
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "getBalance", e);
        }
        return 0.0;
    }

    public void setBalance(UUID uuid, double amount) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO balances (uuid, balance) VALUES (?, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET balance = excluded.balance")) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "setBalance", e);
        }
    }

    public void addTotalEarned(UUID uuid, double amount) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO balances (uuid, balance, total_earned) VALUES (?, 0, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET total_earned = total_earned + excluded.total_earned")) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "addTotalEarned", e);
        }
    }

    public List<Map.Entry<UUID, Double>> getTopEarners(int limit) {
        List<Map.Entry<UUID, Double>> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT uuid, total_earned FROM balances WHERE total_earned > 0 " +
                "ORDER BY total_earned DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AbstractMap.SimpleEntry<>(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getDouble("total_earned")));
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "getTopEarners", e);
        }
        return result;
    }

    public long getSoldToday(String material) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT sold FROM daily_sales WHERE material = ? AND date = ?")) {
            ps.setString(1, material);
            ps.setString(2, LocalDate.now().toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("sold");
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "getSoldToday", e);
        }
        return 0;
    }

    public void addSoldToday(String material, long amount) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO daily_sales (material, date, sold) VALUES (?, ?, ?) " +
                "ON CONFLICT(material, date) DO UPDATE SET sold = sold + ?")) {
            ps.setString(1, material);
            ps.setString(2, LocalDate.now().toString());
            ps.setLong(3, amount);
            ps.setLong(4, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "addSoldToday", e);
        }
    }

    public int[] getLevelData(UUID uuid) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT level, xp FROM buyer_levels WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[]{rs.getInt("level"), rs.getInt("xp")};
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "getLevelData", e);
        }
        return new int[]{1, 0};
    }

    public void saveLevelData(UUID uuid, int level, int xp) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO buyer_levels (uuid, level, xp) VALUES (?, ?, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET level = excluded.level, xp = excluded.xp")) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, level);
            ps.setInt(3, xp);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "saveLevelData", e);
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "close", e);
        }
    }
}
