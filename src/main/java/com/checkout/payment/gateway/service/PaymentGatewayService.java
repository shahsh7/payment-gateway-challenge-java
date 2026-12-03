package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import jakarta.validation.Validator;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final Validator validator;

  public PaymentGatewayService(
      PaymentsRepository paymentsRepository,
      Validator validator) {
    this.paymentsRepository = paymentsRepository;
    this.validator = validator;
  }

  public Optional<Payment> getPaymentById(UUID id) {
    LOG.debug("Requesting access to payment with ID {}", id);
    return paymentsRepository.get(id);
  }
}
