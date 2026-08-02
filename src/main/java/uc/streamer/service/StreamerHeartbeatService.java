/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.service;

import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import uc.streamer.dto.StreamerRegistrationDTO;
import uc.streamer.exception.StreamerHeartbeatException;

@Slf4j
@Service
@RequiredArgsConstructor
public class StreamerHeartbeatService {

  private final RestTemplate orchestratorRestTemplate;

  @Value("${streamer.name:default-streamer}")
  private String streamerName;

  @Value("${orchestrator.url:http://localhost:8080}")
  private String orchestratorBaseURL;

  @Value("${session.cap:10}")
  private int sessionCap;

  @Value("${server.port:8081}")
  private int port;

  @Value("${storage.root-path}")
  private String vodRootPath;

  private final AtomicBoolean isRegistered = new AtomicBoolean(false);

  public boolean isStreamerRegistered() {
    return isRegistered.get();
  }

  @Scheduled(fixedRate = 10000, initialDelay = 10000)
  public void sendHeartbeat() {

    if (!isStreamerRegistered()) {
      log.warn(
          "[{}] Skipping heartbeat pulse: Streamer is not registered with Orchestrator.",
          streamerName);
      return;
    }

    String heartbeatUrl = orchestratorBaseURL + "/api/v1/streamers/heartbeat/" + streamerName;

    log.debug("[{}] Sending health check pulse to orchestrator...", streamerName);

    try {
      orchestratorRestTemplate.postForEntity(heartbeatUrl, null, String.class);
      log.info("[{}] Heartbeat acknowledged by orchestrator.", streamerName);
    } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.NOT_FOUND
          || e.getStatusCode() == HttpStatus.BAD_REQUEST) {
        log.error(
            "[{}] Heartbeat rejected! Streamer is no longer recognized by the orchestrator.",
            streamerName);
        isRegistered.set(false);
      } else {
        log.error("[{}] Heartbeat failed due to client error: {}", streamerName, e.getStatusCode());
      }
    } catch (RestClientException e) {
      throw new StreamerHeartbeatException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }

  @Scheduled(fixedRate = 30000, initialDelay = 30000)
  public void checkForRegistrationRecovery() {
    if (isRegistered.get()) {
      return;
    }

    log.info(
        "[{}] Disconnected state detected. Running scheduled background registration check...",
        streamerName);
    registerWithOrchestrator();
  }

  @EventListener(ApplicationReadyEvent.class)
  public void registerWithOrchestrator() {
    String registrationUrl = orchestratorBaseURL + "/api/v1/streamers";
    StreamerRegistrationDTO payload =
        StreamerRegistrationDTO.builder()
            .streamerName(streamerName)
            .port(port)
            .rootVodPath(vodRootPath)
            .capacity(sessionCap)
            .build();

    log.info("[{}] Initiating startup self-registration at: {}", streamerName, registrationUrl);

    try {
      orchestratorRestTemplate.postForEntity(registrationUrl, payload, String.class);
      log.info("[{}] Initialization registration payload delivered successfully.", streamerName);
      isRegistered.set(true);

    } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.CONFLICT) {
        log.info(
            "[{}] Re-established connection: Streamer is already registered with the orchestrator. Proceeding normally.",
            streamerName);
        isRegistered.set(true);
      } else {
        log.error(
            "[{}] Registration rejected by orchestrator-client rules ({})",
            streamerName,
            e.getStatusCode());
        isRegistered.set(false);
      }
    } catch (RestClientException e) {
      log.error(
          "[{}] Core registration failed. Cluster discovery might be impaired. " + "Error: {}",
          streamerName,
          e.getMessage());

      isRegistered.set(false);
    }
  }
}
