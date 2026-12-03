package com.checkout.payment.gateway.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(String status, String message, List<ValidationError> errors) {
  public record ValidationError(String field, String message) {}
}
