package com.checkout.payment.gateway.api;

import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Payments", description = "Endpoints for processing and retrieving payments")
public class PaymentGatewayController {

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @GetMapping("/payment/{id}")
  public ResponseEntity<PaymentResponse> getPostPaymentById(@PathVariable UUID id) {
    return paymentGatewayService.getPaymentById(id)
        .map(PaymentResponse::from)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PostMapping("/payment")
  public ResponseEntity<PaymentResponse> processPayment(@RequestBody PostPaymentRequest request) {
    Payment payment = paymentGatewayService.processPayment(request);
    return ResponseEntity.ok(PaymentResponse.from(payment));
  }

}
