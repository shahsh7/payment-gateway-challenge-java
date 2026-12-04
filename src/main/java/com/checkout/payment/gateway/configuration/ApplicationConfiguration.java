package com.checkout.payment.gateway.configuration;

import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ApplicationConfiguration {

  @Bean
  public RestClient bankRestClient(
      RestClient.Builder builder,
      @Value("${bank.url}") String baseUrl,
      @Value("${bank.connect-timeout:10s}") Duration connectTimeout,
      @Value("${bank.read-timeout:10s}") Duration readTimeout) {

    ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.DEFAULTS
        .withConnectTimeout(connectTimeout)
        .withReadTimeout(readTimeout);

    return builder
        .baseUrl(baseUrl)
        .requestFactory(ClientHttpRequestFactories.get(settings))
        .build();
  }

  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
