package com.lsb.user_servicce;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class UserController {

    private final List<Map<String, Object>> users = List.of(
            Map.of("id", 1, "name", "Alice"),
            Map.of("id", 2, "name", "Bob")
    );

    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of("service", "user-service", "status", "UP");
    }

    @GetMapping("/users")
    public List<Map<String, Object>> getUsers() {
        return users;
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> getUser(@PathVariable int id) {
        return users.stream()
                .filter(u -> u.get("id").equals(id))
                .findFirst()
                .orElse(Map.of("error", "User " + id + " not found"));
    }
}
