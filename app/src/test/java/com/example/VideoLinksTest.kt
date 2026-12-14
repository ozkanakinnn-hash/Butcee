package com.example

import com.example.util.VideoLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoLinksTest {
  @Test fun oynatmaListesi() {
    assertEquals("PL20NShNnMarP3AyR_GF8xuLYemBJyxSEP",
      VideoLinks.parsePlaylist("https://youtube.com/playlist?list=PL20NShNnMarP3AyR_GF8xuLYemBJyxSEP&si=lpjsKpCTvYu6uHYv"))
    assertEquals("PL20NShNnMarP3AyR_GF8xuLYemBJyxSEP", VideoLinks.parsePlaylist(" PL20NShNnMarP3AyR_GF8xuLYemBJyxSEP "))
    assertNull(VideoLinks.parsePlaylist(""))
    assertNull(VideoLinks.parsePlaylist("<script>"))
  }

  @Test fun video() {
    assertEquals("IsJTAdC3-Jw", VideoLinks.parseVideo("https://www.youtube.com/live/IsJTAdC3-Jw?si=W2q8sTZTPiwLkPTA"))
    assertEquals("IsJTAdC3-Jw", VideoLinks.parseVideo("https://www.youtube.com/watch?v=IsJTAdC3-Jw"))
    assertEquals("IsJTAdC3-Jw", VideoLinks.parseVideo("https://youtu.be/IsJTAdC3-Jw"))
    assertEquals("IsJTAdC3-Jw", VideoLinks.parseVideo("IsJTAdC3-Jw"))
    assertNull(VideoLinks.parseVideo("abc\"onload"))
  }
}
