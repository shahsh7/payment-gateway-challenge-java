package com.checkout.payment.gateway.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.checkout.payment.gateway.api.PostPaymentRequest;
import com.checkout.payment.gateway.exception.BankRejectedRequestException;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@RestClientTest
class HttpBankGatewayTest {

  @Autowired
  private RestClient.Builder restClientBuilder;

  private MockRestServiceServer server;
  private HttpBankGateway bankGateway;

  @BeforeEach
  void setUp() {
    server = MockRestServiceServer.bindTo(restClientBuilder).build();
    bankGateway = new HttpBankGateway(restClientBuilder.baseUrl("http://localhost:8080").build());
  }

  @Test
  void whenBankAuthorizesThenAuthorizedResponseAndFormattedExpiryAreSentAndParsed() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.expiry_date").value("04/2099"))
        .andRespond(withSuccess("""
            {"authorized": true, "authorization_code": "auth-123"}
            """, MediaType.APPLICATION_JSON));

    BankPaymentResponse response = bankGateway.processPayment(sampleRequest());

    assertThat(response.authorized()).isTrue();
    assertThat(response.authorizationCode()).isEqualTo("auth-123");
    server.verify();
  }

  @Test
  void whenBankDeclinesThenDeclinedResponseIsReturned() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withSuccess("""
            {"authorized": false}
            """, MediaType.APPLICATION_JSON));

    BankPaymentResponse response = bankGateway.processPayment(sampleRequest());

    assertThat(response.authorized()).isFalse();
    server.verify();
  }

  @Test
  void whenBankReturns4xxThenBankRejectedRequestExceptionIsThrown() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withBadRequest());

    assertThatThrownBy(() -> bankGateway.processPayment(sampleRequest()))
        .isInstanceOf(BankRejectedRequestException.class);
  }

  @Test
  void whenBankReturns503ThenBankUnavailableExceptionIsThrown() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withServiceUnavailable());

    assertThatThrownBy(() -> bankGateway.processPayment(sampleRequest()))
        .isInstanceOf(BankUnavailableException.class);
  }

  @Test
  void whenBankTimesOutThenBankUnavailableExceptionIsThrown() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(req -> {
          throw new SocketTimeoutException("Read timed out");
        });

    assertThatThrownBy(() -> bankGateway.processPayment(sampleRequest()))
        .isInstanceOf(BankUnavailableException.class);
  }

  private static PostPaymentRequest sampleRequest() {
    return new PostPaymentRequest("2222405343248877", 4, 2099, "GBP", 1050, "123");
  }
}
