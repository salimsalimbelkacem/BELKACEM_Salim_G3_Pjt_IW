package com.revisia.auth.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @JsonDeserialize(using = TrimmedStringDeserializer.class)
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 72) String password
) {
}
