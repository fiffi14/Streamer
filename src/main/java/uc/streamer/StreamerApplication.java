/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StreamerApplication {

  public static void main(String[] args) {
    SpringApplication.run(StreamerApplication.class, args);
  }
}
