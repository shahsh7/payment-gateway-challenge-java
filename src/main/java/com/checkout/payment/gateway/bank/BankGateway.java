package com.checkout.payment.gateway.bank;

import com.checkout.payment.gateway.api.PostPaymentRequest;

public interface BankGateway {

  BankPaymentResponse processPayment(PostPaymentRequest request);
}
