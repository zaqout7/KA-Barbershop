package com.kabarbershop.database;

import com.kabarbershop.model.Customer;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class CustomerDao extends JdbcDao<Customer> {
    public CustomerDao(Database database) {
        super(database, "customer", "customer_id");
    }

    public List<Customer> search(String text) {
        String pattern = searchPattern(text);
        return database.read(connection -> query(connection, this::map, """
                SELECT * FROM customer
                WHERE (fname || ' ' || lname) ILIKE ? ESCAPE '!' OR phonenumber ILIKE ? ESCAPE '!'
                  OR customer_id::text = ?
                ORDER BY lname, fname, customer_id
                """, pattern, pattern, text == null ? "" : text.strip().replaceFirst("^#", "")));
    }

    void requireUnusedPhone(Connection connection, String phone, Integer excludedId) throws SQLException {
        String digits = phone.replaceAll("[^0-9]", "");
        if (!digits.isEmpty() && exists(connection, """
                SELECT 1 FROM customer
                WHERE regexp_replace(phonenumber, '[^0-9]', '', 'g') = ?
                  AND phonenumber <> ? AND customer_id IS DISTINCT FROM ? LIMIT 1
                """, digits, phone, excludedId)) {
            throw new BusinessException("This phone number already belongs to a customer. Use the existing customer.");
        }
    }

    Customer insert(Connection connection, String firstName, String lastName, String phone) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO customer (customer_id, fname, lname, phonenumber)
                VALUES (?, ?, ?, ?) RETURNING *
                """, nextId(connection), firstName, lastName, phone);
    }

    Customer update(Connection connection, int id, String firstName, String lastName, String phone) throws SQLException {
        require(connection, id);
        return returning(connection, this::map, """
                UPDATE customer SET fname = ?, lname = ?, phonenumber = ? WHERE customer_id = ? RETURNING *
                """, firstName, lastName, phone, id);
    }

    @Override
    Customer map(ResultSet row) throws SQLException {
        return new Customer(row.getInt("customer_id"), row.getString("fname"), row.getString("lname"),
                row.getString("phonenumber"));
    }
}
