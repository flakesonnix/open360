// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GalleryLabelTest {
    @Test public void badgeClassifiesByMimeWithRawFirst() {
        assertEquals("PHOTO", GalleryLabel.badge("IMG_1.JPG"));
        assertEquals("VIDEO", GalleryLabel.badge("VID.MP4"));
        assertEquals("RAW", GalleryLabel.badge("X.INSP"));
        assertEquals("RAW", GalleryLabel.badge("Y.INSV"));
        assertEquals("FILE", GalleryLabel.badge("notes.txt"));
        assertEquals("FILE", GalleryLabel.badge(null));
    }

    @Test public void glyphMatchesBadge() {
        assertEquals("📷", GalleryLabel.glyph("IMG_1.JPG"));
        assertEquals("🎬", GalleryLabel.glyph("VID.MP4"));
        assertEquals("◎", GalleryLabel.glyph("X.INSP"));
        assertEquals("◎", GalleryLabel.glyph("Y.INSV"));
        assertEquals("📄", GalleryLabel.glyph("notes.txt"));
        assertEquals("📄", GalleryLabel.glyph(null));
    }

    @Test public void sizeLabelFormatsMegabytesOrDash() {
        assertEquals("0.0 MB", GalleryLabel.sizeLabel(0));
        assertEquals("1.0 MB", GalleryLabel.sizeLabel(1048576));
        assertEquals("—", GalleryLabel.sizeLabel(-1));
    }

    @Test public void displayNameSanitizesFileName() {
        assertEquals("evil.jpg", GalleryLabel.displayName("../evil.jpg"));
        assertEquals("file", GalleryLabel.displayName(null));
    }

    @Test public void downloadableRequiresNonBlankUrl() {
        assertFalse(GalleryLabel.downloadable(null));
        assertFalse(GalleryLabel.downloadable(""));
        assertFalse(GalleryLabel.downloadable("  "));
        assertTrue(GalleryLabel.downloadable("http://x"));
    }

    @Test public void badgeRawPrecedenceForUppercaseInsvInspAndVideoExtensions() {
        assertEquals("RAW", GalleryLabel.badge("clip.INSV"));
        assertEquals("RAW", GalleryLabel.badge("photo.INSP"));
        assertEquals("VIDEO", GalleryLabel.badge("clip.lrv"));
        assertEquals("VIDEO", GalleryLabel.badge("clip.mov"));
        assertEquals("FILE", GalleryLabel.badge("README"));
    }

    @Test public void sizeLabelHandlesNegativeAndLargeValues() {
        assertEquals("—", GalleryLabel.sizeLabel(-100));
        assertEquals("1024.0 MB", GalleryLabel.sizeLabel(1073741824L));
    }

    @Test public void downloadableRejectsWhitespaceOnlyUrl() {
        assertFalse(GalleryLabel.downloadable(" \t\n "));
    }

    @Test public void displayNameStripsControlCharacters() {
        assertEquals("ab.jpg", GalleryLabel.displayName("\001a\037b\177.jpg"));
        assertEquals("ab.jpg", GalleryLabel.displayName("a\tb.jpg"));
    }
}
