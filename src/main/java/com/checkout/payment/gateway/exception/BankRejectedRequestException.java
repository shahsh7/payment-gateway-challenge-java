package com.checkout.payment.gateway.exception;

public class BankRejectedRequestException extends RuntimeException {

  public BankRejectedRequestException(String message, Throwable cause) {
    super(message, cause);
  }
}
