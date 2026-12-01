package com.github.victormpcmun.bookmark2html;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChromeProfilesTest {

    @TempDir
    Path userData;

    private ChromeProfiles profiles;

    @BeforeEach
    void writeLocalState() throws IOException {
        // The directories are numbered in creation order, so they do not follow the names
        writeLocalState("""
                {"profile":{"last_used":"Profile 12","info_cache":{
                  "Profile 12":{"name":"Personal"},
                  "Profile 7":{"name":"Work"},
                  "Profile 3":{"name":"Hobby"}}}}""");
        profiles = new ChromeProfiles(userData);
    }

    private void writeLocalState(String json) throws IOException {
        Files.writeString(userData.resolve("Local State"), json);
    }

    @Test
    void findsTheDirectoryOfAProfileByTheNameItShows() {
        assertEquals(userData.resolve("Profile 7"), profiles.directoryOf("Work"));
        assertEquals(userData.resolve("Profile 12"), profiles.directoryOf("Personal"));
    }

    @Test
    void ignoresCaseAndSurroundingSpaces() {
        assertEquals(userData.resolve("Profile 3"), profiles.directoryOf("  hOBBy "));
    }

    @Test
    void anUnknownNameFailsListingTheProfilesAvailable() {
        ExportException error = assertThrows(ExportException.class, () -> profiles.directoryOf("Wrok"));

        assertTrue(error.getMessage().contains("no Chrome profile named 'Wrok'"), error.getMessage());
        assertTrue(error.getMessage().contains("Hobby, Personal, Work"), error.getMessage());
    }

    @Test
    void failsWhenThereIsNoLocalStateFile() {
        ChromeProfiles missing = new ChromeProfiles(userData.resolve("elsewhere"));

        ExportException error = assertThrows(ExportException.class, () -> missing.directoryOf("Personal"));

        assertTrue(error.getMessage().contains("cannot find the Chrome profiles"), error.getMessage());
    }

    @Test
    void failsWhenLocalStateHoldsNoProfile() throws IOException {
        writeLocalState("{\"profile\":{\"info_cache\":{}}}");

        ExportException error = assertThrows(ExportException.class, () -> profiles.directoryOf("Personal"));

        assertTrue(error.getMessage().contains("no Chrome profile found"), error.getMessage());
    }
}
