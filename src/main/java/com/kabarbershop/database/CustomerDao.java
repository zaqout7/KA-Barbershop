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
                ORDER BY lname, fname, customer_id
                """, pattern, pattern));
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
