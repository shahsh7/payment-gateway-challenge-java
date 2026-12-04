package com.checkout.payment.gateway.bank;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BankPaymentRequest(
    @JsonProperty("card_number") String cardNumber,
    @JsonProperty("expiry_date") String expiryDate,
    String currency,
    int amount,
    String cvv
) {

  @Override
  public String toString() {
    String lastFour = (cardNumber != null && cardNumber.length() >= 4)
        ? cardNumber.substring(cardNumber.length() - 4)
        : "****";
    return "BankPaymentRequest[cardNumber=REDACTED, expiryDate=" + expiryDate +
        ", currency=" + currency + ", amount=" + amount + ", cvv=***]";
  }
}
