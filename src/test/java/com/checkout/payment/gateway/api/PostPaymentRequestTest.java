package com.checkout.payment.gateway.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PostPaymentRequestTest {

  @Test
  void toString_shouldMaskSensitiveData() {
    String cardNumber = "4111222233334444";
    String cvv = "987";

    PostPaymentRequest request = new PostPaymentRequest(
        cardNumber,
        12,
        2030,
        "GBP",
        1000,
        cvv
    );

    String result = request.toString();

    // Ensure full sensitive values are omitted
    assertFalse(result.contains(cardNumber), "Full card number must not be exposed in toString");
    assertFalse(result.contains("411122223333"), "Leading card digits must be masked");
    assertFalse(result.contains(cvv), "CVV must not be exposed in toString");

    // Ensure expected masked formatting is present
    assertTrue(result.contains("cardNumber=****4444"), "Last four digits of card number should be visible");
    assertTrue(result.contains("cvv=***"), "CVV should be masked");
  }

  @Test
  void toString_shouldHandleNullOrShortCardNumbersSafely() {
    PostPaymentRequest nullCardRequest = new PostPaymentRequest(
        null, 12, 2030, "USD", 500, "123"
    );
    PostPaymentRequest shortCardRequest = new PostPaymentRequest(
        "12", 12, 2030, "USD", 500, "123"
    );

    assertEquals(
        "PostPaymentRequest[cardNumber=********, expiryMonth=12, expiryYear=2030, currency=USD, amount=500, cvv=***]",
        nullCardRequest.toString()
    );
    assertEquals(
        "PostPaymentRequest[cardNumber=********, expiryMonth=12, expiryYear=2030, currency=USD, amount=500, cvv=***]",
        shortCardRequest.toString()
    );
  }
}
