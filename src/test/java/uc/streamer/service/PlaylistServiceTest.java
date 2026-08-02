/* Copyright 2026 UnitedCloud. All rights reserved. */
package uc.streamer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

class PlaylistServiceTest {

  private PlaylistService service;

  @TempDir Path tempDir;

  @BeforeEach
  void setUp() {
    service = new PlaylistService();

    String testStoragePath = tempDir.resolve("streamer_s1").toString();

    ReflectionTestUtils.setField(service, "serverPort", "8080");
    ReflectionTestUtils.setField(service, "storageRootPath", testStoragePath);
    ReflectionTestUtils.setField(service, "hlsVersion", 7);
  }

  @Test
  @DisplayName("Should build master playlist from descriptor files")
  void shouldBuildMasterPlaylist() throws Exception {
    // Pravimo folder unutar našeg testnog storage-a: tempDir/streamer_s1/movie_1
    Path asset = tempDir.resolve("streamer_s1/movie_1");
    Files.createDirectories(asset);

    Path hp3500 = asset.resolve("hp3500_descriptor.txt");
    Files.writeString(
        hp3500, "#EXT-X-STREAM-INF:BANDWIDTH=3500000,RESOLUTION=1920x1080,FRAME-RATE=25.0");

    String result = service.buildMasterPlaylist("movie_1", "m3u8", "abc");

    assertThat(result)
        .contains(
            "http://localhost:8080/api/v1/vod/stream?asset=movie_1&profile=hp3500&player=m3u8&session=abc");
  }

  @Test
  @DisplayName("Should build variant playlist from .ts segments")
  void shouldBuildVariantPlaylist() throws Exception {
    // POPRAVLJENO: Putanja sada prati novi root-path format unutar streamer_s1 foldera
    Path profile = tempDir.resolve("streamer_s1/movie_1/hp3500");
    Files.createDirectories(profile);

    Files.writeString(profile.resolve("seg001_3800.ts"), "");
    Files.writeString(profile.resolve("seg002_3800.ts"), "");

    String result = service.buildVariantPlaylist("movie_1", "hp3500", "m3u8", "abc");

    assertThat(result)
        .contains("#EXTM3U")
        .contains("#EXT-X-VERSION:7")
        .contains("#EXT-X-TARGETDURATION:4")
        .contains("#EXT-X-PLAYLIST-TYPE:VOD")
        .contains("#EXTINF:3.800,")
        .contains(
            "http://localhost:8080/api/v1/vod/stream?asset=movie_1&profile=hp3500&player=m3u8&session=abc&fragment=seg001_3800.ts")
        .contains(
            "http://localhost:8080/api/v1/vod/stream?asset=movie_1&profile=hp3500&player=m3u8&session=abc&fragment=seg002_3800.ts")
        .contains("#EXT-X-ENDLIST");
  }

  @Test
  @DisplayName("Should throw exception when asset folder does not exist")
  void shouldThrowWhenAssetMissing() {
    assertThatThrownBy(() -> service.buildMasterPlaylist("missing_asset", "m3u8", "abc"))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("Master playlist build failed");
  }

  @Test
  @DisplayName("Should throw exception when variant folder does not exist")
  void shouldThrowWhenVariantFolderMissing() {
    assertThatThrownBy(() -> service.buildVariantPlaylist("movie_1", "hp9999", "m3u8", "abc"))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("Variant playlist build failed");
  }
}
