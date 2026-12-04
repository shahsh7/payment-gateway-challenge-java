package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.api.PostPaymentRequest;
import java.util.UUID;

public record Payment(
    UUID id,
    PaymentStatus status,
    String lastFourCardDigits,
    int expiryMonth,
    int expiryYear,
    String currency,
    int amount
) {

  public static Payment from(PostPaymentRequest request, boolean isAuthorized) {
    PaymentStatus status = isAuthorized ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;

    return new Payment(
        UUID.randomUUID(),
        status,
        extractLastFourDigits(request.cardNumber()),
        request.expiryMonth(),
        request.expiryYear(),
        request.currency(),
        request.amount()
    );
  }

  private static String extractLastFourDigits(String cardNumber) {
    if (cardNumber != null && cardNumber.matches(".*\\d{4}$")) {
      return cardNumber.substring(cardNumber.length() - 4);
    }
    return "";
  }
}

