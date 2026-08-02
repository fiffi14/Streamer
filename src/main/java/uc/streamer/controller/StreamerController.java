/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uc.streamer.exception.StreamingRequestException;
import uc.streamer.manager.SessionManager;
import uc.streamer.service.PlaylistService;

@Slf4j
@RestController
@RequestMapping("/api/v1/vod")
@RequiredArgsConstructor
@CrossOrigin(
    origins = "*",
    allowedHeaders = "*",
    exposedHeaders = {"Content-Length", "Content-Type"})
public class StreamerController {

  private final PlaylistService playlistService;
  private final SessionManager sessionManager;

  @Value("${storage.root-path}")
  private String storageRootPath;

  @GetMapping("/stream")
  public ResponseEntity<?> handleStreamingRequest(
      @RequestParam("asset") String asset,
      @RequestParam("player") String playerType,
      @RequestParam(value = "session", required = false) String sessionID,
      @RequestParam(value = "profile", required = false) String profile,
      @RequestParam(value = "fragment", required = false) String fragment) {

    if (!playerType.equals("m3u8") && !playerType.equals("ts")) {
      return ResponseEntity.badRequest().body("Only HLS (m3u8) or TS (mpeg2) player is supported.");
    }

    if (profile == null && fragment == null) {

      String validatedSessionId = sessionManager.verifyAndRegisterSession(asset, sessionID);
      log.info(
          "Serving master manifest for asset: {} under session: {}", asset, validatedSessionId);

      String master = playlistService.buildMasterPlaylist(asset, playerType, validatedSessionId);

      return ResponseEntity.ok()
          .contentType(MediaType.parseMediaType("application/vnd.apple.mpegurl; charset=UTF-8"))
          .body(master);
    }

    if (!sessionManager.isValid(sessionID)) {
      log.warn("Blocked playback request. Session ID is expired or missing: {}", sessionID);
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body("Streaming session has expired or is invalid.");
    }

    if (profile != null && fragment == null) {
      log.info("Serving variant playlist for profile: {} | Session: {}", profile, sessionID);
      String variant = playlistService.buildVariantPlaylist(asset, profile, playerType, sessionID);

      return ResponseEntity.ok()
          .contentType(MediaType.parseMediaType("application/vnd.apple.mpegurl; charset=UTF-8"))
          .body(variant);
    }

    log.info(
        "Serving fragment: {}, for profile: {} | Session: {}",
        fragment + ".ts",
        profile,
        sessionID);

    Path path = Paths.get(storageRootPath, asset, profile, fragment);
    if (!Files.exists(path)) {
      throw new StreamingRequestException(
          HttpStatus.BAD_REQUEST, "Fragment not found in storage: " + fragment + ".ts");
    }

    try {
      byte[] data = Files.readAllBytes(path);

      return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE, "video/MP2T").body(data);
    } catch (IOException e) {
      throw new StreamingRequestException(HttpStatus.BAD_REQUEST, e.getMessage());
    }
  }
}
