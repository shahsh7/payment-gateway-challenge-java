package com.checkout.payment.gateway.bank;

import com.checkout.payment.gateway.api.PostPaymentRequest;
import com.checkout.payment.gateway.exception.BankRejectedRequestException;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpBankGateway implements BankGateway {

  private static final Logger log = LoggerFactory.getLogger(HttpBankGateway.class);

  private final RestClient client;

  public HttpBankGateway(RestClient bankRestClient) {
    this.client = bankRestClient;
  }

  @Override
  public BankPaymentResponse processPayment(PostPaymentRequest request) {
    String formattedExpiry = String.format("%02d/%d", request.expiryMonth(), request.expiryYear());
    String maskedCard = maskCardNumber(request.cardNumber());

    BankPaymentRequest payload = new BankPaymentRequest(
        request.cardNumber(),
        formattedExpiry,
        request.currency(),
        request.amount(),
        request.cvv()
    );

    log.info("Initiating bank payment request: card={}, amount={}, currency={}",
        maskedCard, request.amount(), request.currency());

    try {
      BankPaymentResponse reply = client.post()
          .uri("/payments")
          .body(payload)
          .retrieve()
          .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
            int status = res.getStatusCode().value();
            log.warn("Bank rejected payment request (4xx): status={}, card={}",
                status, maskedCard);
            throw new BankRejectedRequestException(
                "Bank rejected payment request with status " + status, null);
          })
          .onStatus(HttpStatusCode::is5xxServerError, (req, res) -> {
            int status = res.getStatusCode().value();
            log.error("Bank upstream server error (5xx): status={}, card={}", status, maskedCard);
            throw new BankUnavailableException(
                "Bank server error with status " + status, null);
          })
          .body(BankPaymentResponse.class);

      if (reply == null) {
        log.error("Bank returned empty response body: card={}, amount={}, currency={}",
            maskedCard, request.amount(), request.currency());
        throw new BankUnavailableException("Bank returned a blank response", null);
      }

      log.info("Bank payment processed: authorized={}, card={}, authCodePresent={}",
          reply.authorized(), maskedCard, reply.authorizationCode() != null);

      return reply;

    } catch (ResourceAccessException ex) {
      log.error("Network or timeout error communicating with bank: card={}, reason={}",
          maskedCard, ex.getMessage(), ex);
      throw new BankUnavailableException(
          "Network timeout or connection failure communicating with bank", ex);

    } catch (RestClientException ex) {
      log.error("Unexpected RestClient error communicating with bank: card={}, reason={}",
          maskedCard, ex.getMessage(), ex);
      throw new BankUnavailableException("Could not communicate with bank", ex);
    }

  }



  private String maskCardNumber(String cardNumber) {
    if (cardNumber == null || cardNumber.length() < 4) {
      return "****";
    }
    return "****" + cardNumber.substring(cardNumber.length() - 4);
  }
}
