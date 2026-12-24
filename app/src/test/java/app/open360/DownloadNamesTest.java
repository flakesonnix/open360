// SPDX-License-Identifier: Apache-2.0
package app.open360;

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

    @Test public void mimeForCaseInsensitiveExtensions() {
        assertEquals("image/jpeg", DownloadNames.mimeFor("photo.JPG"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("photo.JpG"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("photo.JPEG"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("IMG.INSP"));
        assertEquals("image/jpeg", DownloadNames.mimeFor("IMG.InSp"));
        assertEquals("video/mp4", DownloadNames.mimeFor("VID.Mp4"));
        assertEquals("video/mp4", DownloadNames.mimeFor("VID.mP4"));
        assertEquals("video/mp4", DownloadNames.mimeFor("LRV_001.LRV"));
        assertEquals("video/mp4", DownloadNames.mimeFor("LRV_001.LrV"));
        assertEquals("video/quicktime", DownloadNames.mimeFor("clip.MOV"));
        assertEquals("video/quicktime", DownloadNames.mimeFor("clip.Mov"));
    }

    @Test public void mimeForUnrecognizedEmptyNullDefaultOctetStream() {
        assertEquals("application/octet-stream", DownloadNames.mimeFor(null));
        assertEquals("application/octet-stream", DownloadNames.mimeFor(""));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("   "));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("file.txt"));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("file.gif"));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("file.mp4x"));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("filejpg"));
        assertEquals("application/octet-stream", DownloadNames.mimeFor("file."));
        assertEquals("application/octet-stream", DownloadNames.mimeFor(".hidden"));
    }

    @Test public void sanitizeStripsTraversalAndAbsolutePaths() {
        assertEquals("secret.jpg", DownloadNames.sanitizeFileName("../secret.jpg"));
        assertEquals("passwd", DownloadNames.sanitizeFileName("../../etc/passwd"));
        assertEquals("evil.jpg", DownloadNames.sanitizeFileName("..\\evil.jpg"));
        assertEquals("evil.jpg", DownloadNames.sanitizeFileName("..\\..\\evil.jpg"));
        assertEquals("IMG.JPG", DownloadNames.sanitizeFileName("/storage/emulated/0/DCIM/IMG.JPG"));
        assertEquals("VID.MP4", DownloadNames.sanitizeFileName("C:\\DCIM\\100MEDIA\\VID.MP4"));
        assertEquals("photo.jpg", DownloadNames.sanitizeFileName("\\\\server\\share\\photo.jpg"));
        assertEquals("photo.jpg", DownloadNames.sanitizeFileName("./photo.jpg"));
    }

    @Test public void sanitizeTrailingSlashReturnsFile() {
        assertEquals("file", DownloadNames.sanitizeFileName("some/dir/"));
        assertEquals("file", DownloadNames.sanitizeFileName("/absolute/path/"));
        assertEquals("file", DownloadNames.sanitizeFileName("../"));
        assertEquals("file", DownloadNames.sanitizeFileName("./"));
        assertEquals("file", DownloadNames.sanitizeFileName("dir\\"));
        assertEquals("file", DownloadNames.sanitizeFileName("dir\\subdir\\"));
    }

    @Test public void sanitizeStripsControlChars() {
        assertEquals("ab.jpg", DownloadNames.sanitizeFileName("a\nb.jpg"));
        assertEquals("ab.mov", DownloadNames.sanitizeFileName("a\rb.mov"));
        assertEquals("ab.mp4", DownloadNames.sanitizeFileName("a\tb.mp4"));
        assertEquals("ab.jpg", DownloadNames.sanitizeFileName("a\u007Fb.jpg"));
        assertEquals("abc.jpg", DownloadNames.sanitizeFileName("a\u0000b\u000Bc.jpg"));
        assertEquals("file.jpg", DownloadNames.sanitizeFileName("\u0001\u001Ffile.jpg"));
    }

    @Test public void sanitizeDotSegmentsReturnFile() {
        assertEquals("file", DownloadNames.sanitizeFileName("."));
        assertEquals("file", DownloadNames.sanitizeFileName(" . "));
        assertEquals("file", DownloadNames.sanitizeFileName(" .. "));
    }

    @Test public void sanitizeTrimsWhitespaceAndPreservesInternalSpaces() {
        assertEquals("clip.mov", DownloadNames.sanitizeFileName("  clip.mov  "));
        assertEquals("VID.MP4", DownloadNames.sanitizeFileName("   VID.MP4   "));
        assertEquals("my photo.jpg", DownloadNames.sanitizeFileName("my photo.jpg"));
        assertEquals("my  photo 001.jpg", DownloadNames.sanitizeFileName("my  photo 001.jpg"));
        assertEquals("IMG 001.INSP", DownloadNames.sanitizeFileName("IMG 001.INSP"));
        assertEquals("a b c.mov", DownloadNames.sanitizeFileName("  a b c.mov  "));
    }
}
