// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class DownloadNamesTest {
    @Test public void mimeForKnownExtensions() {
        assertEquals("image/jpeg", DownloadNames.mimeFor("IMG.JPG"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("photo.jpeg"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("IMG_001.insp"));
        assertEquals("video/mp4", DownloadNames.mimeFor("VID_001.MP4"));
        assertEquals("video/mp4", DownloadNames.mimeFor("LRV_001.lrv"));
        assertEquals("video/quicktime", DownloadNames.mimeFor("clip.mov"));
    }

    @Test public void mimeForUnknownDefaultsOctetStream() {
        assertEquals("application/octet-stream", DownloadNames.mimeFor(null));
        assertEquals("application/octet-stream", DownloadNames.mimeFor(""));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("noext"));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("archive.zip"));
    }

    @Test public void sanitizeStripsPathsAndControls() {
        assertEquals("b.JPG", DownloadNames.sanitizeFileName("../../a/b.JPG"));
        assertEquals("IMG.JPG", DownloadNames.sanitizeFileName("C:\\DCIM\\IMG.JPG"));
        assertEquals("ab.jpg", DownloadNames.sanitizeFileName("a\u0000b\u001F.jpg"));
        assertEquals("file", DownloadNames.sanitizeFileName(null));
        assertEquals("file", DownloadNames.sanitizeFileName("   "));
        assertEquals("file", DownloadNames.sanitizeFileName("//"));
        assertEquals("file", DownloadNames.sanitizeFileName(".."));
        assertEquals("IMG_001.insp", DownloadNames.sanitizeFileName("  IMG_001.insp  "));
    }
}
