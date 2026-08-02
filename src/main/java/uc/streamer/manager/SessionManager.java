/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.manager;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import uc.orchestrator.kafka.streamer.StreamerCapacityEvent;
import uc.streamer.exception.StreamingRequestException;

@Slf4j
@Component
@RequiredArgsConstructor
public class SessionManager {

  @Data
  @AllArgsConstructor
  @Builder(toBuilder = true)
  private static class ClientInfo {
    private final String asset;
    private Instant lastHeartbeat;
    private final Instant initialStartTime;
  }

  private final KafkaTemplate<String, StreamerCapacityEvent> kafkaTemplate;

  @Value("${kafka.topic.capacity-reporting:streamer-capacity-topic}")
  private String capacityTopic;

  private final Map<String, ClientInfo> activeSessions = new ConcurrentHashMap<>();

  @Value("${streamer.name:default-streamer}")
  private String streamerName;

  @Value("${session.cap:5}")
  private int sessionNumberCap;

  @Value("${session.expiration-ms:45000}")
  private long expirationTimeMs;

  private ScheduledExecutorService cleanerService;

  /**
   * Helper worker method to build the Avro data structure and asynchronously dispatch metrics
   * payload straight to Kafka.
   */
  private void sendCapacityUpdate(int currentCount) {
    try {
      StreamerCapacityEvent event =
          StreamerCapacityEvent.newBuilder()
              .setStreamerName(streamerName)
              .setActiveSessions(currentCount)
              .setTimestamp(Instant.now().toEpochMilli())
              .build();

      log.debug(
          "[{}] Publishing metric telemetry message to Kafka topic '{}' -> Active Load: {}",
          streamerName,
          capacityTopic,
          currentCount);

      kafkaTemplate
          .send(capacityTopic, streamerName, event)
          .whenComplete(
              (result, ex) -> {
                if (ex != null) {
                  log.error(
                      "[{}] Failed to deliver Kafka capacity reporting telemetry.",
                      streamerName,
                      ex);
                }
              });
    } catch (Exception e) {
      log.error(
          "[{}] Error constructing or passing message down to Kafka engine wrapper layer.",
          streamerName,
          e);
    }
  }

  @PreDestroy
  public void shutdown() {
    log.info("[{}] Streamer node shutting down cleanly.", streamerName);
    if (cleanerService != null) {
      cleanerService.shutdown();
    }

    sendCapacityUpdate(0);
  }

  private void cleanExpiredSessions() {
    Instant now = Instant.now();
    int initialSize = activeSessions.size();

    activeSessions
        .entrySet()
        .removeIf(
            entry -> {
              boolean isExpired =
                  ChronoUnit.MILLIS.between(entry.getValue().getLastHeartbeat(), now)
                      > expirationTimeMs;
              if (isExpired) {
                log.info("[{}] Evicting expired session: {}", streamerName, entry.getKey());
              }
              return isExpired;
            });

    if (activeSessions.size() < initialSize) {
      sendCapacityUpdate(activeSessions.size());
    }
  }

  @PostConstruct
  public void init() {
    this.cleanerService =
        Executors.newSingleThreadScheduledExecutor(
            runnable -> {
              Thread thread = new Thread(runnable, "session-cleaner-thread");
              thread.setDaemon(true);
              return thread;
            });

    this.cleanerService.scheduleAtFixedRate(this::cleanExpiredSessions, 5, 60, TimeUnit.SECONDS);
    this.cleanerService.scheduleAtFixedRate(
        () -> sendCapacityUpdate(activeSessions.size()), 10, 15, TimeUnit.SECONDS);
    log.info(
        "[{}] SessionManager initialized. Capacity Cap: {}, Expiration: {}ms",
        streamerName,
        sessionNumberCap,
        expirationTimeMs);
    sendCapacityUpdate(activeSessions.size());
  }

  public String verifyAndRegisterSession(String asset, String orchestratorSessionID) {
    if (orchestratorSessionID == null || orchestratorSessionID.isEmpty()) {
      log.error("Rejected streaming request: No session ID provided by client.");
      throw new StreamingRequestException(HttpStatus.BAD_REQUEST, "No session id was provided.");
    }

    Instant now = Instant.now();

    if (activeSessions.containsKey(orchestratorSessionID)) {
      return orchestratorSessionID;
    }

    synchronized (activeSessions) {
      if (activeSessions.size() < sessionNumberCap) {
        // Register the asset tracking block locally in high-performance concurrent map
        activeSessions.put(orchestratorSessionID, new ClientInfo(asset, now, now));

        log.info(
            "["
                + streamerName
                + "] Successfully registered and adopted session: "
                + orchestratorSessionID
                + " for asset: "
                + asset);

        sendCapacityUpdate(activeSessions.size());

        return orchestratorSessionID;
      }
    }

    log.error(
        "["
            + streamerName
            + "] Rejecting session "
            + orchestratorSessionID
            + " | Hardware node capacity cap reached ("
            + sessionNumberCap
            + ")!");
    throw new StreamingRequestException(
        HttpStatus.BAD_REQUEST, "Error verifying and registering the session id.");
  }

  // called when not building master playlist
  public boolean isValid(String sessionId) {
    if (sessionId == null || sessionId.isEmpty()) {
      return false;
    }

    ClientInfo info = activeSessions.get(sessionId);
    if (info != null) {
      Instant now = Instant.now();

      // Check if it managed to expire in the gap between background sweeps
      if (ChronoUnit.MILLIS.between(info.getLastHeartbeat(), now) > expirationTimeMs) {
        activeSessions.remove(sessionId);
        log.warn(
            "["
                + streamerName
                + "] Session "
                + sessionId
                + " failed validity check due to timeout.");
        sendCapacityUpdate(activeSessions.size());
        return false;
      }

      info.setLastHeartbeat(now);
      return true;
    }

    return false;
  }
}
