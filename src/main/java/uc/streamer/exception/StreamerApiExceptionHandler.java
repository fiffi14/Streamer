/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import uc.streamer.constant.StringLiterals;

@Slf4j
@RestControllerAdvice
public class StreamerApiExceptionHandler {

  private Map<String, Object> createErrorBody(
      String message, String timestamp, int status, String reason) {

    Map<String, Object> body = new LinkedHashMap<>();
    body.put(StringLiterals.MESSAGE, message);
    body.put(StringLiterals.TIMESTAMP, timestamp);
    body.put(StringLiterals.STATUS, status);
    body.put(StringLiterals.ERROR, reason);

    return body;
  }

  @ExceptionHandler(StreamingRequestException.class)
  public ResponseEntity<Object> handleStreamingRequestException(StreamingRequestException ex) {
    log.error("Service exception intercepted: {} - Status: {}", ex.getMessage(), ex.getStatus());

    Map<String, Object> body =
        this.createErrorBody(
            ex.getMessage(),
            Instant.now().toString(),
            ex.getStatus().value(),
            ex.getStatus().getReasonPhrase());

    return new ResponseEntity<>(body, ex.getStatus());
  }
}
