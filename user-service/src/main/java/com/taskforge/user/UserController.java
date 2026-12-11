package com.taskforge.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository repository;

    public UserController(UserRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<User> list() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public User get(@PathVariable UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));
    }

    @PutMapping("/{id}")
    public User update(@PathVariable UUID id, @Valid @RequestBody UserRequest request) {
        User user = get(id);
        user.update(request.username(), request.email(), request.displayName());
        return repository.save(user);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        repository.delete(get(id));
        return ResponseEntity.noContent().build();
    }

    public record UserRequest(
            @NotBlank @Size(max = 80) String username,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 120) String displayName) {
    }
}
