package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.entity.DatabaseTest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Service
public class DatabaseTestService {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseTestService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<DatabaseTest> rowMapper =
            (rs, rowNum) -> {

                DatabaseTest test = new DatabaseTest();

                test.setId(rs.getLong("id"));
                test.setMessage(rs.getString("message"));

                Timestamp timestamp = rs.getTimestamp("created_at");

                if (timestamp != null) {
                    test.setCreatedAt(timestamp.toLocalDateTime());
                }

                return test;
            };

    // CREATE
    public DatabaseTest save(DatabaseTest test) {

        jdbcTemplate.update(
                "INSERT INTO db_connection_test (message) VALUES (?)",
                test.getMessage()
        );

        return jdbcTemplate.queryForObject(
                "SELECT id, message, created_at " +
                        "FROM db_connection_test " +
                        "WHERE id = LAST_INSERT_ID()",
                rowMapper
        );
    }

    // READ ALL
    public List<DatabaseTest> getAll() {

        return jdbcTemplate.query(
                "SELECT id, message, created_at " +
                        "FROM db_connection_test ORDER BY id DESC",
                rowMapper
        );
    }

    // READ BY ID
    public Optional<DatabaseTest> getById(Long id) {

        List<DatabaseTest> results = jdbcTemplate.query(
                "SELECT id, message, created_at " +
                        "FROM db_connection_test WHERE id = ?",
                rowMapper,
                id
        );

        return results.stream().findFirst();
    }

    // UPDATE
    public boolean update(Long id, DatabaseTest test) {

        int rowsUpdated = jdbcTemplate.update(
                "UPDATE db_connection_test " +
                        "SET message = ? WHERE id = ?",
                test.getMessage(),
                id
        );

        return rowsUpdated > 0;
    }

    // DELETE
    public boolean delete(Long id) {

        int rowsDeleted = jdbcTemplate.update(
                "DELETE FROM db_connection_test WHERE id = ?",
                id
        );

        return rowsDeleted > 0;
    }
}

