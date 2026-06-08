package com.sunjin.monitoring.config;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InfluxConfig {

  @Bean
  @ConditionalOnProperty(prefix = "monitoring.influx", name = "enabled", havingValue = "true")
  InfluxDBClient influxDBClient(InfluxProperties properties) {
    return InfluxDBClientFactory.create(
        properties.url(),
        properties.token().toCharArray(),
        properties.org(),
        properties.bucket()
    );
  }
}
