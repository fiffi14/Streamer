/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.service;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import uc.streamer.builder.MasterPlaylistBuilder;
import uc.streamer.builder.VariantPlaylistBuilder;

@Service
@Slf4j
public class PlaylistService {

  @Value("${server.port}")
  private String serverPort;

  @Value("${storage.root-path}")
  private String storageRootPath;

  @Value("${hls.playlist.version:7}")
  private int hlsVersion;

  // master playlist
  public String buildMasterPlaylist(String asset, String player, String sessionId) {

    Path assetFolder = Paths.get(storageRootPath, asset);

    String baseUrl = "http://localhost:" + serverPort;
    try (Stream<Path> files = Files.list(assetFolder)) {

      List<Path> descriptorFiles =
          files
              .filter(p -> p.getFileName().toString().endsWith("_descriptor.txt"))
              .collect(Collectors.toList());

      MasterPlaylistBuilder builder = new MasterPlaylistBuilder(hlsVersion);

      for (Path descriptor : descriptorFiles) {

        String fileName = descriptor.getFileName().toString();
        String profile = fileName.replace("_descriptor.txt", "");

        String header = Files.readString(descriptor).trim();

        String variantUrl =
            baseUrl
                + "/api/v1/vod/stream?asset="
                + asset
                + "&profile="
                + profile
                + "&player="
                + player
                + "&session="
                + sessionId;
        builder.addVariant(header, variantUrl);
      }

      return builder.build();

    } catch (IOException e) {
      log.error("Failed master playlist for {}", asset, e);
      throw new RuntimeException("Master playlist build failed");
    }
  }

  // variant playlist
  public String buildVariantPlaylist(
      String asset, String profile, String player, String sessionId) {

    Path profileFolder = Paths.get(storageRootPath, asset, profile);
    String baseUrl = "http://localhost:" + serverPort;

    try (Stream<Path> files = Files.list(profileFolder)) {
      List<String> segments =
          files
              .filter(p -> p.getFileName().toString().endsWith(".ts"))
              .map(p -> p.getFileName().toString())
              .sorted()
              .collect(Collectors.toList());

      return new VariantPlaylistBuilder(
              segments, player, sessionId, asset, profile, hlsVersion, baseUrl)
          .build();
    } catch (IOException e) {
      log.error("Failed variant playlist for {}/{}", asset, profile, e);
      throw new RuntimeException("Variant playlist build failed");
    }
  }
}
