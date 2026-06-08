package com.sunjin.monitoring;

import com.sunjin.monitoring.config.InfluxProperties;
import com.sunjin.monitoring.config.MonitoringCorsProperties;
import com.sunjin.monitoring.config.SimulatorProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
    InfluxProperties.class,
    MonitoringCorsProperties.class,
    SimulatorProperties.class
})
public class MonitoringSystemApplication {

  public static void main(String[] args) {
    SpringApplication.run(MonitoringSystemApplication.class, args);
  }
}
