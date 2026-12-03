package com.checkout.payment.gateway.model;

import java.util.UUID;

public record Payment(
    UUID id,
    PaymentStatus status,
    int lastFourCardDigits,
    int expiryMonth,
    int expiryYear,
    String currency,
    int amount
) {

}

