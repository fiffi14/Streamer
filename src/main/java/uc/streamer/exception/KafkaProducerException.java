/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

public class KafkaProducerException extends RuntimeException {

  @Getter private final HttpStatus status;

  public KafkaProducerException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }
}
