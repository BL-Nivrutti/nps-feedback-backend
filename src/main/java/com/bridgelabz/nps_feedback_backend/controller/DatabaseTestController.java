package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.entity.DatabaseTest;
import com.bridgelabz.nps_feedback_backend.service.DatabaseTestService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/db-test")
public class DatabaseTestController {

    private final DatabaseTestService databaseTestService;

    public DatabaseTestController(
            DatabaseTestService databaseTestService) {

        this.databaseTestService = databaseTestService;
    }

    // CREATE
    @PostMapping
    public ResponseEntity<DatabaseTest> create(
            @RequestBody DatabaseTest test) {

        DatabaseTest saved =
                databaseTestService.save(test);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(saved);
    }

    // READ ALL
    @GetMapping
    public ResponseEntity<List<DatabaseTest>> getAll() {

        return ResponseEntity.ok(
                databaseTestService.getAll()
        );
    }

    // READ BY ID
    @GetMapping("/{id}")
    public ResponseEntity<DatabaseTest> getById(
            @PathVariable Long id) {

        return databaseTestService.getById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // UPDATE
    @PutMapping("/{id}")
    public ResponseEntity<String> update(
            @PathVariable Long id,
            @RequestBody DatabaseTest test) {

        boolean updated =
                databaseTestService.update(id, test);

        if (updated) {
            return ResponseEntity.ok(
                    "Record updated successfully in centralized database"
            );
        }

        return ResponseEntity.notFound().build();
    }

    // DELETE
    @DeleteMapping("/{id}")
    public ResponseEntity<String> delete(
            @PathVariable Long id) {

        boolean deleted =
                databaseTestService.delete(id);

        if (deleted) {
            return ResponseEntity.ok(
                    "Record deleted successfully from centralized database"
            );
        }

        return ResponseEntity.notFound().build();
    }
}

