package com.lsb.user_servicce;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Users", description = "Read user data")
public class UserController {

    private final List<Map<String, Object>> users = List.of(
            Map.of("id", 1, "name", "Alice"),
            Map.of("id", 2, "name", "Bob")
    );

    @GetMapping("/")
    @Operation(summary = "Service status", description = "Returns the service name and UP when it is running")
    public Map<String, String> home() {
        return Map.of("service", "user-service", "status", "UP");
    }

    @GetMapping("/users")
    @Operation(summary = "List all users")
    public List<Map<String, Object>> getUsers() {
        return users;
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Get one user by id", description = "Returns an error message if no user has this id")
    public Map<String, Object> getUser(@Parameter(description = "User id", example = "1") @PathVariable int id) {
        return users.stream()
                .filter(u -> u.get("id").equals(id))
                .findFirst()
                .orElse(Map.of("error", "User " + id + " not found"));
    }
}
