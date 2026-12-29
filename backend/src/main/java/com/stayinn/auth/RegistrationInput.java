package com.stayinn.auth;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record RegistrationInput(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull @Pattern(regexp = "[0-9]{10}") String mobile,
        @NotNull @Size(min = 12, max = 128)
        @Pattern(regexp = "(?s)(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).*")
        String password,
        @NotNull String confirmPassword) {
    public RegistrationInput {
        if (email != null) email = email.strip().toLowerCase(Locale.ROOT);
        if (fullName != null) fullName = fullName.strip();
    }

    @AssertTrue
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isConfirmationMatching() {
        return password != null && password.equals(confirmPassword);
    }

    @Override public String toString() { return "RegistrationInput[redacted]"; }
}
