/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.constant;

public final class HlsTags {

  private HlsTags() {}

  public static final String EXTM3U = "#EXTM3U";
  public static final String VERSION = "#EXT-X-VERSION";
  public static final String INDEPENDENT_SEGMENTS = "#EXT-X-INDEPENDENT-SEGMENTS";
  // variant playlist tags
  public static final String INF = "#EXTINF";
  public static final String PLAYLIST_TYPE = "#EXT-X-PLAYLIST-TYPE";
  public static final String TARGET_DURATION = "#EXT-X-TARGETDURATION";
  public static final String MEDIA_SEQUENCE = "#EXT-X-MEDIA-SEQUENCE";
  public static final String ENDLIST = "#EXT-X-ENDLIST";
}
