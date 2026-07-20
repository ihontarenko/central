package net.innoventa.central.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateTranslationValueRequest(
    @NotBlank String value
) {
}
