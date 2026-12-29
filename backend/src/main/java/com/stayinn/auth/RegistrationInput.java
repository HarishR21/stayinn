package com.stayinn.auth;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record RegistrationInput(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull @Pattern(regexp = "[0-9]{10}") String mobile,
        @NotNull @Size(min = 12, max = 128)
        @Pattern(regexp = "(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9])(?=.*[^A-Za-z0-9\\s]).*")
        String password,
        @NotNull String confirmPassword,
        @Pattern(regexp="GUEST|PARTNER") String registrationType,
        @Size(max=150) String businessName) {
    public RegistrationInput(String fullName,String email,String mobile,String password,String confirmPassword) {
        this(fullName,email,mobile,password,confirmPassword,"GUEST",null);
    }

    @AssertTrue
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isBusinessValid() {
        return "PARTNER".equals(registrationType) ? businessName != null && !businessName.isBlank() : businessName == null;
    }
    public RegistrationInput {
        if (email != null) email = email.strip().toLowerCase(Locale.ROOT);
        if (fullName != null) fullName = fullName.strip();
        if (businessName != null) businessName = businessName.strip();
    }

    @AssertTrue
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isConfirmationMatching() {
        return password != null && password.equals(confirmPassword);
    }

    @Override public String toString() { return "RegistrationInput[redacted]"; }
}
