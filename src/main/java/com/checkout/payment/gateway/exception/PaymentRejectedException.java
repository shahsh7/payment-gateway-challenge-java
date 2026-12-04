package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.api.ErrorResponse.ValidationError;
import java.util.List;

public class PaymentRejectedException extends RuntimeException {
  private final List<ValidationError> errors;
  public PaymentRejectedException( List<ValidationError> errors) {
    super("Payment validation failed");
    this.errors = List.copyOf(errors);
  }

  public List<ValidationError> getErrors() {
    return errors;
  }
}
