/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

public class StreamingRequestException extends RuntimeException {
  @Getter private final HttpStatus status;

  public StreamingRequestException(HttpStatus status, String msg) {
    super(msg);
    this.status = status;
  }
}
