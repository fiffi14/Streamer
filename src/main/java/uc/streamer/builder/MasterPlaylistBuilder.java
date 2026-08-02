/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.builder;

import java.util.ArrayList;
import java.util.List;
import uc.streamer.constant.HlsTags;

public class MasterPlaylistBuilder {

  private static class Variant {
    private final String header;
    private final String url;

    public Variant(String header, String url) {
      this.header = header;
      this.url = url;
    }
  }

  private final List<Variant> variants = new ArrayList<>();
  private final int hlsVersion;

  public MasterPlaylistBuilder(int hlsVersion) {
    this.hlsVersion = hlsVersion;
  }

  public void addVariant(String header, String url) {
    variants.add(new Variant(header, url));
  }

  public String build() {

    StringBuilder sb = new StringBuilder();

    sb.append(HlsTags.EXTM3U).append("\n");
    sb.append(HlsTags.VERSION).append(":").append(hlsVersion).append("\n");
    sb.append(HlsTags.INDEPENDENT_SEGMENTS).append("\n\n");

    for (Variant v : variants) {
      sb.append(v.header).append("\n");
      sb.append(v.url).append("\n");
    }

    return sb.toString();
  }
}
