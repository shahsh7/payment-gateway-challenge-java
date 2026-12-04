package com.checkout.payment.gateway.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.checkout.payment.gateway.api.ErrorResponse.ValidationError;
import com.checkout.payment.gateway.api.PostPaymentRequest;
import com.checkout.payment.gateway.bank.BankGateway;
import com.checkout.payment.gateway.bank.BankPaymentResponse;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import com.checkout.payment.gateway.exception.PaymentRejectedException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentStatus;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayServiceTest {

  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);

  @Mock
  private BankGateway bankGateway;

  @Mock
  private PaymentsRepository paymentsRepository;

  private PaymentGatewayService service;

  @BeforeEach
  void setUp() {
    Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    service = new PaymentGatewayService(bankGateway, FIXED_CLOCK, paymentsRepository, validator);
  }

  @Test
  void whenBankAuthorizesPaymentThenAuthorizedPaymentIsSavedAndReturned() {
    PostPaymentRequest request = validRequest();
    when(bankGateway.processPayment(request))
        .thenReturn(new BankPaymentResponse(true, "auth-123"));

    Payment result = service.processPayment(request);

    assertThat(result.id()).isNotNull();
    assertThat(result.status()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(result.lastFourCardDigits()).isEqualTo("8877");
    assertThat(result.currency()).isEqualTo("GBP");
    assertThat(result.amount()).isEqualTo(1050);
    verify(paymentsRepository).add(result);
  }

  @Test
  void whenBankDeclinesPaymentThenDeclinedPaymentIsSavedAndReturned() {
    PostPaymentRequest request = validRequest();
    when(bankGateway.processPayment(request))
        .thenReturn(new BankPaymentResponse(false, null));

    Payment result = service.processPayment(request);

    assertThat(result.id()).isNotNull();
    assertThat(result.status()).isEqualTo(PaymentStatus.DECLINED);
    verify(paymentsRepository).add(result);
  }

  @Test
  void whenBankThrowsUnavailableThenExceptionPropagatesAndNothingIsSaved() {
    PostPaymentRequest request = validRequest();
    when(bankGateway.processPayment(request))
        .thenThrow(new BankUnavailableException("Bank unavailable", null));

    assertThatThrownBy(() -> service.processPayment(request))
        .isInstanceOf(BankUnavailableException.class);

    verifyNoInteractions(paymentsRepository);
  }

  @Test
  void whenRequestIsNullThenRejectedExceptionIsThrownWithoutCallingBankOrRepo() {
    assertThatThrownBy(() -> service.processPayment(null))
        .isInstanceOf(PaymentRejectedException.class)
        .satisfies(ex -> assertThat(((PaymentRejectedException) ex).getErrors())
            .extracting(ValidationError::field)
            .containsExactly("request"));

    verifyNoInteractions(bankGateway, paymentsRepository);
  }

  @Test
  void whenMultipleFieldsAreInvalidThenAllValidationErrorsAreCollected() {
    PostPaymentRequest invalidRequest =
        new PostPaymentRequest("123", 13, 2020, "JPY", -5, "1");

    assertThatThrownBy(() -> service.processPayment(invalidRequest))
        .isInstanceOf(PaymentRejectedException.class)
        .satisfies(ex -> assertThat(((PaymentRejectedException) ex).getErrors())
            .extracting(ValidationError::field)
            .contains("cardNumber", "expiryMonth", "currency", "amount", "cvv"));

    verifyNoInteractions(bankGateway, paymentsRepository);
  }

  @Test
  void cardExpiringInCurrentMonth_isValidRequest() {
    PostPaymentRequest request = new PostPaymentRequest("2222405343248877", 06, 2026, "GBP", 1050, "123");;
    when(bankGateway.processPayment(request))
        .thenReturn(new BankPaymentResponse(true, "auth-123"));

    Payment result = service.processPayment(request);

    assertThat(result.id()).isNotNull();
    assertThat(result.status()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(result.lastFourCardDigits()).isEqualTo("8877");
    assertThat(result.currency()).isEqualTo("GBP");
    assertThat(result.amount()).isEqualTo(1050);
    verify(paymentsRepository).add(result);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidRequests")
  void whenValidationFailsThenRejectedExceptionContainsFailingFieldAndNothingIsCalled(
      String scenario, String expectedField, PostPaymentRequest invalidRequest) {

    assertThatThrownBy(() -> service.processPayment(invalidRequest))
        .isInstanceOf(PaymentRejectedException.class)
        .satisfies(ex -> assertThat(((PaymentRejectedException) ex).getErrors())
            .extracting(ValidationError::field)
            .contains(expectedField));

    verifyNoInteractions(bankGateway, paymentsRepository);
  }

  @Test
  void whenGettingPaymentByIdThenRepositoryResultIsReturned() {
    UUID id = UUID.randomUUID();
    Payment payment = new Payment(id, PaymentStatus.AUTHORIZED, "8877", 12, 2099, "GBP", 1050);
    when(paymentsRepository.get(id)).thenReturn(Optional.of(payment));

    assertThat(service.getPaymentById(id)).contains(payment);
  }

  private static Stream<Arguments> invalidRequests() {
    return Stream.of(
        // Card number: required, numeric, 14-19 digits
        Arguments.of("null card number", "cardNumber",
            new PostPaymentRequest(null, 12, 2099, "GBP", 100, "123")),
        Arguments.of("blank card number", "cardNumber",
            new PostPaymentRequest("   ", 12, 2099, "GBP", 100, "123")),
        Arguments.of("non-numeric card number", "cardNumber",
            new PostPaymentRequest("22224053432488AB", 12, 2099, "GBP", 100, "123")),
        Arguments.of("card number < 14 digits", "cardNumber",
            new PostPaymentRequest("1234567890123", 12, 2099, "GBP", 100, "123")),
        Arguments.of("card number > 19 digits", "cardNumber",
            new PostPaymentRequest("12345678901234567890", 12, 2099, "GBP", 100, "123")),

        // Expiry month & year: required, month 1-12, date strictly in future
        Arguments.of("null expiry month", "expiryMonth",
            new PostPaymentRequest("2222405343248877", null, 2099, "GBP", 100, "123")),
        Arguments.of("expiry month < 1", "expiryMonth",
            new PostPaymentRequest("2222405343248877", 0, 2099, "GBP", 100, "123")),
        Arguments.of("expiry month > 12", "expiryMonth",
            new PostPaymentRequest("2222405343248877", 13, 2099, "GBP", 100, "123")),
        Arguments.of("null expiry year", "expiryYear",
            new PostPaymentRequest("2222405343248877", 12, null, "GBP", 100, "123")),
        Arguments.of("past year expiry", "expiryDate",
            new PostPaymentRequest("2222405343248877", 12, 2025, "GBP", 100, "123")),
        Arguments.of("past month in current year", "expiryDate",
            new PostPaymentRequest("2222405343248877", 5, 2026, "GBP", 100, "123")),

        // Currency: required, GBP/USD/EUR
        Arguments.of("null currency", "currency",
            new PostPaymentRequest("2222405343248877", 12, 2099, null, 100, "123")),
        Arguments.of("unsupported currency", "currency",
            new PostPaymentRequest("2222405343248877", 12, 2099, "JPY", 100, "123")),
        Arguments.of("lowercase currency", "currency",
            new PostPaymentRequest("2222405343248877", 12, 2099, "gbp", 100, "123")),

        // Amount: required, positive integer (> 0)
        Arguments.of("null amount", "amount",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", null, "123")),
        Arguments.of("zero amount", "amount",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 0, "123")),
        Arguments.of("negative amount", "amount",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", -10, "123")),

        // CVV: required, numeric, 3-4 digits
        Arguments.of("null cvv", "cvv",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 100, null)),
        Arguments.of("non-numeric cvv", "cvv",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 100, "12A")),
        Arguments.of("cvv < 3 digits", "cvv",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 100, "12")),
        Arguments.of("cvv > 4 digits", "cvv",
            new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 100, "12345"))
    );
  }

  private static PostPaymentRequest validRequest() {
    return new PostPaymentRequest("2222405343248877", 12, 2099, "GBP", 1050, "123");
  }

}
