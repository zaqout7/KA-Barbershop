package com.kabarbershop.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

abstract class JdbcDao<T> {
    final Database database;
    private final String table;
    private final String idColumn;

    JdbcDao(Database database, String table, String idColumn) {
        this.database = database;
        this.table = table;
        this.idColumn = idColumn;
    }

    abstract T map(ResultSet rows) throws SQLException;

    public Optional<T> find(int id) {
        return database.read(connection -> find(connection, id));
    }

    public List<T> list() {
        return database.read(connection ->
                query(connection, this::map, "SELECT * FROM " + table + " ORDER BY " + idColumn));
    }

    Optional<T> find(Connection connection, int id) throws SQLException {
        return query(connection, this::map, "SELECT * FROM " + table + " WHERE " + idColumn + " = ?", id)
                .stream().findFirst();
    }

    T require(Connection connection, int id) throws SQLException {
        return find(connection, id).orElseThrow(() -> missing(id));
    }

    BusinessException missing(int id) {
        return new BusinessException("No " + table.replace('_', ' ') + " exists with ID " + id + ".");
    }

    void delete(Connection connection, int id) throws SQLException {
        if (execute(connection, "DELETE FROM " + table + " WHERE " + idColumn + " = ?", id) == 0) {
            throw missing(id);
        }
    }

    int nextId(Connection connection) throws SQLException {
        // This lock conflicts with INSERT, UPDATE and DELETE until this transaction ends.
        // The original schema has no sequences. Table and column names come from DAO constants.
        try (var lock = connection.prepareStatement("LOCK TABLE " + table + " IN SHARE ROW EXCLUSIVE MODE")) {
            lock.execute();
        }
        long next = query(connection, rows -> rows.getLong(1),
                "SELECT GREATEST(COALESCE(MAX(" + idColumn + "), 0), 0)::bigint + 1 FROM " + table).getFirst();
        if (next > Integer.MAX_VALUE) {
            throw new BusinessException("The database has reached the ID limit for " + table.replace('_', ' ') + ".");
        }
        return (int) next;
    }

    @FunctionalInterface
    interface RowMapper<R> {
        R map(ResultSet row) throws SQLException;
    }

    static <R> List<R> query(Connection connection, RowMapper<R> mapper, String sql, Object... parameters)
            throws SQLException {
        try (var statement = prepare(connection, sql, parameters);
             var rows = statement.executeQuery()) {
            List<R> results = new ArrayList<>();
            while (rows.next()) {
                results.add(mapper.map(rows));
            }
            return List.copyOf(results);
        }
    }

    static int execute(Connection connection, String sql, Object... parameters) throws SQLException {
        try (var statement = prepare(connection, sql, parameters)) {
            return statement.executeUpdate();
        }
    }

    static <R> R returning(Connection connection, RowMapper<R> mapper, String sql, Object... parameters)
            throws SQLException {
        return query(connection, mapper, sql, parameters).stream().findFirst()
                .orElseThrow(() -> new BusinessException("The record changed or was removed. Refresh the data and retry."));
    }

    static boolean exists(Connection connection, String sql, Object... parameters) throws SQLException {
        return !query(connection, rows -> true, sql, parameters).isEmpty();
    }

    static String searchPattern(String text) {
        String trimmed = text == null ? "" : text.strip();
        return "%" + trimmed.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static PreparedStatement prepare(Connection connection, String sql, Object[] parameters)
            throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            return statement;
        } catch (SQLException | RuntimeException error) {
            try {
                statement.close();
            } catch (SQLException closeFailure) {
                error.addSuppressed(closeFailure);
            }
            throw error;
        }
    }
}
