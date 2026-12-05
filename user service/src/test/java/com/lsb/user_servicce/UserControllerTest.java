package com.lsb.user_servicce;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@DisplayName("UserController")
class UserControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("GET / returns service status")
    void home_returnsStatus() throws Exception {
        mockMvc.perform(get("/"))
               .andExpect(status().isOk())
               .andExpect(content().contentType(MediaType.APPLICATION_JSON))
               .andExpect(jsonPath("$.service").value("user-service"))
               .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("GET /users returns all users")
    void getUsers_returnsAll() throws Exception {
        mockMvc.perform(get("/users"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", hasSize(2)))
               .andExpect(jsonPath("$[0].name").value("Alice"))
               .andExpect(jsonPath("$[1].name").value("Bob"));
    }

    @Nested
    @DisplayName("GET /users/{id}")
    class GetUser {

        @ParameterizedTest(name = "id {0} → {1}")
        @CsvSource({"1, Alice", "2, Bob"})
        void returnsUser_whenExists(int id, String name) throws Exception {
            mockMvc.perform(get("/users/{id}", id))
                   .andExpect(status().isOk())
                   .andExpect(jsonPath("$.id").value(id))
                   .andExpect(jsonPath("$.name").value(name));
        }

        @Test
        @DisplayName("returns an error message when the user does not exist")
        void returnsError_whenMissing() throws Exception {
            mockMvc.perform(get("/users/{id}", 99))
                   .andExpect(status().isOk())
                   .andExpect(jsonPath("$.error").value("User 99 not found"));
        }

        @Test
        @DisplayName("returns 400 when id is not a number")
        void returns400_whenIdNotNumber() throws Exception {
            mockMvc.perform(get("/users/{id}", "abc"))
                   .andExpect(status().isBadRequest());
        }
    }
}
