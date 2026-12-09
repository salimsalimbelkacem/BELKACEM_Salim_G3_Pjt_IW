package com.revisia.auth.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @JsonDeserialize(using = TrimmedStringDeserializer.class)
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @JsonDeserialize(using = TrimmedStringDeserializer.class)
        @NotBlank @Size(max = 100) String firstName,
        @JsonDeserialize(using = TrimmedStringDeserializer.class)
        @NotBlank @Size(max = 100) String lastName
) {
}
