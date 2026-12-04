package com.checkout.payment.gateway.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record PostPaymentRequest(
    @JsonProperty("card_number")
    @NotBlank(message = "Card number is required")
    @Pattern(regexp = "^[0-9]{14,19}$", message = "Card number must be between 14 and 19 numeric digits")
    String cardNumber,

    @JsonProperty("expiry_month")
    @NotNull(message = "Expiry month is required")
    @Min(value = 1, message = "Expiry month must be between 1 and 12")
    @Max(value = 12, message = "Expiry month must be between 1 and 12")
    Integer expiryMonth,

    @JsonProperty("expiry_year")
    @NotNull(message = "Expiry year is required")
    @Max(value = 9999, message = "Expiry year should be max 9999")
    Integer expiryYear,

    @NotBlank(message = "Currency is required")
    @Pattern(regexp = "^(USD|GBP|EUR)$", message = "Currency must be one of: USD, GBP, EUR")
    String currency,

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be a positive integer in minor currency units")
    Integer amount,

    @NotBlank(message = "CVV is required")
    @Pattern(regexp = "^[0-9]{3,4}$", message = "CVV must be 3 or 4 numeric digits")
    String cvv
) {


  @Override
  public String toString() {
    String lastFour = (cardNumber != null && cardNumber.length() >= 4)
        ? cardNumber.substring(cardNumber.length() - 4)
        : "****";
    return "PostPaymentRequest[cardNumber=****" + lastFour +
        ", expiryMonth=" + expiryMonth +
        ", expiryYear=" + expiryYear +
        ", currency=" + currency +
        ", amount=" + amount +
        ", cvv=***]";
  }
}
