package com.github.victormpcmun.bookmark2html;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookmarksFileLocatorTest {

    @TempDir
    Path tempDir;

    @Test
    void takesTheFirstCandidateThatExists() throws IOException {
        Path accountBookmarks = Files.createFile(tempDir.resolve("AccountBookmarks"));
        Path bookmarks = Files.createFile(tempDir.resolve("Bookmarks"));

        assertEquals(accountBookmarks, BookmarksFileLocator.firstExisting(accountBookmarks + ";" + bookmarks));
        assertEquals(bookmarks, BookmarksFileLocator.firstExisting(bookmarks + ";" + accountBookmarks));
    }

    @Test
    void skipsTheCandidatesThatDoNotExist() throws IOException {
        Path bookmarks = Files.createFile(tempDir.resolve("Bookmarks"));

        assertEquals(bookmarks, BookmarksFileLocator.firstExisting(tempDir.resolve("AccountBookmarks") + ";" + bookmarks));
    }

    @Test
    void aSingleCandidateStillWorks() {
        assertEquals(TestBookmarks.file(), BookmarksFileLocator.firstExisting(TestBookmarks.file().toString()));
    }

    @Test
    void aProfileDirectoryStandsForTheBookmarksFileInside() {
        Path profileDirectory = TestBookmarks.file().getParent();

        assertEquals(profileDirectory.resolve("Bookmarks"), BookmarksFileLocator.firstExisting(profileDirectory.toString()));
    }

    @Test
    void aProfileDirectoryPrefersTheAccountBookmarksOfRecentChromeVersions() throws IOException {
        Path accountBookmarks = Files.createFile(tempDir.resolve("AccountBookmarks"));
        Files.createFile(tempDir.resolve("Bookmarks"));

        assertEquals(accountBookmarks, BookmarksFileLocator.firstExisting(tempDir.toString()));
    }

    @Test
    void aNameWithNoSeparatorIsTakenAsTheNameOfAProfile() throws IOException {
        Path bookmarks = Files.createFile(profileDirectory().resolve("Bookmarks"));

        assertEquals(bookmarks, BookmarksFileLocator.firstExisting("Work", chromeProfiles()));
    }

    @Test
    void anUnknownProfileNameFailsInsteadOfExportingAnotherProfile() {
        ExportException error = assertThrows(ExportException.class,
                () -> BookmarksFileLocator.firstExisting("Wrok", chromeProfiles()));

        assertTrue(error.getMessage().contains("no Chrome profile named 'Wrok'"), error.getMessage());
    }

    @Test
    void aMistypedPathKeepsFailingAsAPathAndIsNeverTakenForAProfileName() {
        Path mistyped = tempDir.resolve("Bookmrks");

        ExportException error = assertThrows(ExportException.class,
                () -> BookmarksFileLocator.firstExisting(mistyped.toString(), chromeProfiles()));

        assertEquals("no Chrome bookmarks file found, tried: " + mistyped, error.getMessage());
    }

    private ChromeProfiles chromeProfiles() throws IOException {
        Files.writeString(tempDir.resolve("Local State"),
                "{\"profile\":{\"info_cache\":{\"Profile 7\":{\"name\":\"Work\"}}}}");
        return new ChromeProfiles(tempDir);
    }

    private Path profileDirectory() throws IOException {
        return Files.createDirectories(tempDir.resolve("Profile 7"));
    }

    @Test
    void ignoresSpacesAndEmptyCandidates() throws IOException {
        Path bookmarks = Files.createFile(tempDir.resolve("Bookmarks"));

        assertEquals(bookmarks, BookmarksFileLocator.firstExisting(" ; " + bookmarks + " ;"));
    }

    @Test
    void reportsEveryCandidateTriedWhenNoneExists() {
        Path first = tempDir.resolve("AccountBookmarks");
        Path second = tempDir.resolve("Bookmarks");

        ExportException error = assertThrows(ExportException.class,
                () -> BookmarksFileLocator.firstExisting(first + ";" + second));

        assertEquals("no Chrome bookmarks file found, tried: " + first + "; " + second, error.getMessage());
    }

    @Test
    void anEmptyListIsAnError() {
        ExportException error = assertThrows(ExportException.class, () -> BookmarksFileLocator.firstExisting(" ; "));

        assertTrue(error.getMessage().contains("no Chrome bookmarks file given"));
    }
}
