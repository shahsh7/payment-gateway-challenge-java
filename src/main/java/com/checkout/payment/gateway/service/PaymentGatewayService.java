package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.api.ErrorResponse.ValidationError;
import com.checkout.payment.gateway.api.PostPaymentRequest;
import com.checkout.payment.gateway.bank.BankGateway;
import com.checkout.payment.gateway.bank.BankPaymentResponse;
import com.checkout.payment.gateway.exception.PaymentRejectedException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final BankGateway bankGateway;
  private final Clock clock;
  private final PaymentsRepository paymentsRepository;
  private final Validator validator;

  public PaymentGatewayService(
      BankGateway bankGateway,
      Clock clock,
      PaymentsRepository paymentsRepository,
      Validator validator) {
    this.bankGateway = bankGateway;
    this.clock = clock;
    this.paymentsRepository = paymentsRepository;
    this.validator = validator;
  }

  public Optional<Payment> getPaymentById(UUID id) {
    LOG.debug("Requesting access to payment with ID {}", id);
    return paymentsRepository.get(id);
  }

  public Payment processPayment(PostPaymentRequest request) {
    LOG.debug("Processing payment request: {}", request);

    validate(request);

    BankPaymentResponse bankResponse = bankGateway.processPayment(request);
    Payment payment = Payment.from(request, bankResponse != null && bankResponse.authorized());
    paymentsRepository.add(payment);
    return payment;
  }

  private void validate(PostPaymentRequest request) {
    if (request == null) {
      throw new PaymentRejectedException(
          List.of(new ValidationError("request", "Request body must not be null")));
    }

    List<ValidationError> errors = new ArrayList<>();

    validator.validate(request).forEach(violation ->
        errors.add(new ValidationError(
            violation.getPropertyPath().toString(),
            violation.getMessage()))
    );

    if (request.expiryMonth() != null && request.expiryYear() != null) {
      try {
        YearMonth expiry = YearMonth.of(request.expiryYear(), request.expiryMonth());
        if (expiry.isBefore(YearMonth.now(clock))) {
          errors.add(new ValidationError("expiryDate", "Card expiry date must be in the future"));
        }
      } catch (DateTimeException e) {
        errors.add(new ValidationError("expiryDate", "Invalid card expiry month or year"));
      }
    }

    if (!errors.isEmpty()) {
      throw new PaymentRejectedException(errors);
    }
  }
}
