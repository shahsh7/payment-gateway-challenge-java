package com.checkout.payment.gateway.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentStatus;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {

  @Autowired
  PaymentsRepository paymentsRepository;

  @Autowired
  private MockMvc mvc;

  @Nested
  class GetPaymentAPI {

    @Test
    void whenPaymentExistsThen200WithMaskedCardDetailsIsReturned() throws Exception {
      Payment payment = new Payment(
          UUID.randomUUID(), PaymentStatus.AUTHORIZED, 4321, 12, 2099, "USD", 10);
      paymentsRepository.add(payment);

      mvc.perform(MockMvcRequestBuilders.get("/payment/" + payment.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value(PaymentStatus.AUTHORIZED.getName()))
          .andExpect(jsonPath("$.last_four_card_digits").value(4321))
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
          .andExpect(status().isBadRequest());
    }
  }
}
