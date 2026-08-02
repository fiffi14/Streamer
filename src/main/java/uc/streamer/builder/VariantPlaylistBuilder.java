/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.builder;

import java.util.List;
import uc.streamer.constant.HlsTags;

public class VariantPlaylistBuilder {

  private final List<String> segments;
  private final String player;
  private final String sessionId;
  private final String assetName;
  private final String profile;
  private final int hlsVersion;
  private final String baseUrl;

  public VariantPlaylistBuilder(
      List<String> segments,
      String player,
      String sessionId,
      String assetName,
      String profile,
      int hlsVersion,
      String baseUrl) {
    this.segments = segments;
    this.player = player;
    this.sessionId = sessionId;
    this.assetName = assetName;
    this.profile = profile;
    this.hlsVersion = hlsVersion;
    this.baseUrl = baseUrl;
  }

  public String build() {

    StringBuilder sb = new StringBuilder();

    sb.append(HlsTags.EXTM3U).append("\n");
    sb.append(HlsTags.VERSION).append(":").append(hlsVersion).append("\n");
    sb.append(HlsTags.INDEPENDENT_SEGMENTS).append("\n");

    double maxDuration = 0;

    if (segments != null) {
      for (String filename : segments) {
        double duration = extractDuration(filename);
        maxDuration = Math.max(maxDuration, duration);
      }
    }

    int targetDuration = maxDuration == 0 ? 6 : (int) Math.ceil(maxDuration);

    sb.append(HlsTags.TARGET_DURATION).append(":").append(targetDuration).append("\n");
    sb.append(HlsTags.MEDIA_SEQUENCE).append(":0\n");
    sb.append(HlsTags.PLAYLIST_TYPE).append(":VOD\n\n");

    if (segments != null) {
      for (String filename : segments) {

        double duration = extractDuration(filename);

        sb.append(HlsTags.INF).append(":").append(String.format("%.3f", duration)).append(",\n");

        sb.append(baseUrl)
            .append("/api/v1/vod/stream")
            .append("?asset=")
            .append(assetName)
            .append("&profile=")
            .append(profile)
            .append("&player=")
            .append(player)
            .append("&session=")
            .append(sessionId)
            .append("&fragment=")
            .append(filename)
            .append("\n");
      }
    }

    sb.append(HlsTags.ENDLIST).append("\n");

    return sb.toString();
  }

  private double extractDuration(String filename) {

    String clean = filename.replace(".ts", "");
    String[] parts = clean.split("_");

    double ms = Double.parseDouble(parts[parts.length - 1]);

    return ms / 1000.0;
  }
}
