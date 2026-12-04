package com.checkout.payment.gateway.api;

import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.bank.BankGateway;
import com.checkout.payment.gateway.bank.BankPaymentResponse;
import com.checkout.payment.gateway.exception.BankRejectedRequestException;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentStatus;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {

  @Autowired
  PaymentsRepository paymentsRepository;

  @Autowired
  private MockMvc mvc;

  @MockBean
  private BankGateway bankGateway;

  @Nested
  class GetPaymentAPI {

    @Test
    void whenPaymentExistsThen200WithMaskedCardDetailsIsReturned() throws Exception {
      Payment payment = new Payment(
          UUID.randomUUID(), PaymentStatus.AUTHORIZED, "4321", 12, 2099, "USD", 10);
      paymentsRepository.add(payment);

      mvc.perform(MockMvcRequestBuilders.get("/payment/" + payment.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
          .andExpect(jsonPath("$.last_four_card_digits").value("4321"))
          .andExpect(jsonPath("$.expiry_month").value(12))
          .andExpect(jsonPath("$.expiry_year").value(2099))
          .andExpect(jsonPath("$.currency").value("USD"))
          .andExpect(jsonPath("$.amount").value(10));
    }

    @Test
    void whenPaymentDoesNotExistThen404IsReturned() throws Exception {
      mvc.perform(MockMvcRequestBuilders.get("/payment/" + UUID.randomUUID()))
          .andExpect(status().isNotFound());
    }

    @Test
    void whenPaymentIdIsMalformedThen400IsReturned() throws Exception {
      mvc.perform(MockMvcRequestBuilders.get("/payment/invalid-uuid"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.status").value("Bad Request"));
    }
  }

  @Nested
  class PostPaymentAPI {

    @Test
    void whenBankAuthorizesThenAuthorizedIsReturnedAndRetrievable() throws Exception {
      when(bankGateway.processPayment(any()))
          .thenReturn(new BankPaymentResponse(true, UUID.randomUUID().toString()));

      MvcResult result = mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "2222405343248877",
                    "expiry_month": 12,
                    "expiry_year": 2099,
                    "currency": "GBP",
                    "amount": 1050,
                    "cvv": "123"
                  }
                  """))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").isNotEmpty())
          .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
          .andExpect(jsonPath("$.last_four_card_digits").value("8877"))
          .andReturn();

      String id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
      mvc.perform(MockMvcRequestBuilders.get("/payment/" + id))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()));
    }

    @Test
    void whenBankDeclinesThenDeclinedIsReturnedAndRetrievable() throws Exception {
      when(bankGateway.processPayment(any()))
          .thenReturn(new BankPaymentResponse(false, null));

      MvcResult result = mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "2222405343248878",
                    "expiry_month": 6,
                    "expiry_year": 2099,
                    "currency": "USD",
                    "amount": 500,
                    "cvv": "456"
                  }
                  """))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").isNotEmpty())
          .andExpect(jsonPath("$.status").value(PaymentStatus.DECLINED.getName()))
          .andExpect(jsonPath("$.last_four_card_digits").value("8878"))
          .andReturn();

      String id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
      mvc.perform(MockMvcRequestBuilders.get("/payment/" + id))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value(PaymentStatus.DECLINED.getName()));
    }

    @Test
    void whenValidationFailsThen400WithStructuredFieldErrorsIsReturnedWithoutCallingBank()
        throws Exception {
      mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "123",
                    "expiry_month": 12,
                    "expiry_year": 2099,
                    "currency": "GBP",
                    "amount": 100,
                    "cvv": "123"
                  }
                  """))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.status").value("Rejected"))
          .andExpect(jsonPath("$.id").doesNotExist())
          .andExpect(jsonPath("$.errors[*].field", hasItem("cardNumber")))
          .andExpect(jsonPath("$.errors[?(@.field == 'cardNumber')].message",
              hasItem(not(blankOrNullString()))));

      verifyNoInteractions(bankGateway);
    }

    @Test
    void whenJsonPayloadIsMalformedThen400RejectedIsReturned() throws Exception {
      mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "2222405343248877",
                    "amount": "not-a-number"
                  }
                  """))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.status").value("Rejected"));

      verifyNoInteractions(bankGateway);
    }

    @Test
    void whenBankRejectsWith4xxThen400RejectedIsReturned() throws Exception {
      when(bankGateway.processPayment(any()))
          .thenThrow(new BankRejectedRequestException("Bank rejected request", null));

      mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "2222405343248877",
                    "expiry_month": 12,
                    "expiry_year": 2099,
                    "currency": "EUR",
                    "amount": 200,
                    "cvv": "789"
                  }
                  """))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.status").value("Rejected"));
    }

    @Test
    void whenBankIsUnavailableThen502BadGatewayIsReturned() throws Exception {
      when(bankGateway.processPayment(any()))
          .thenThrow(new BankUnavailableException("Bank unavailable", null));

      mvc.perform(MockMvcRequestBuilders.post("/payment")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "card_number": "2222405343248870",
                    "expiry_month": 12,
                    "expiry_year": 2099,
                    "currency": "EUR",
                    "amount": 200,
                    "cvv": "789"
                  }
                  """))
          .andExpect(status().isBadGateway())
          .andExpect(jsonPath("$.status").value("Bad Gateway"));
    }
  }
}
