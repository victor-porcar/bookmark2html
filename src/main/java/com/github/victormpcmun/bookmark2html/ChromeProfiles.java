package com.github.victormpcmun.bookmark2html;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Turns the name a Chrome profile shows ("Work") into its directory ("Profile 7").
 * <p>
 * The two have nothing to do with each other: the directory is numbered in creation order and the
 * numbers are never reused, so after creating and deleting profiles for a while the name on screen
 * and the number on disk drift apart. Chrome keeps the correspondence in the JSON file "Local
 * State", in profile.info_cache, which is what is read here.
 */
final class ChromeProfiles {

    private static final String LOCAL_STATE_FILE = "Local State";
    private static final String PROFILES_NODE = "profile";
    private static final String PROFILE_NAMES_NODE = "info_cache";
    private static final String PROFILE_NAME_FIELD = "name";

    private static final String WINDOWS_USER_DATA = "AppData\\Local\\Google\\Chrome\\User Data";
    private static final String MAC_USER_DATA = "Library/Application Support/Google/Chrome";
    private static final String LINUX_USER_DATA = ".config/google-chrome";

    private final Path userDataDirectory;

    ChromeProfiles(Path userDataDirectory) {
        this.userDataDirectory = userDataDirectory;
    }

    static ChromeProfiles ofThisComputer() {
        return new ChromeProfiles(userDataDirectoryOfThisComputer());
    }

    /**
     * The directory of the profile shown with that name, ignoring case and surrounding spaces.
     * Fails listing every profile name available, since a name that is not there is a mistake worth
     * seeing: exporting another profile instead would silently publish the wrong bookmarks.
     */
    Path directoryOf(String profileName) {
        String wanted = profileName.strip();
        Map<String, String> profiles = profilesByName();
        return profiles.entrySet().stream()
                .filter(profile -> profile.getKey().equalsIgnoreCase(wanted))
                .map(profile -> userDataDirectory.resolve(profile.getValue()))
                .findFirst()
                .orElseThrow(() -> new ExportException("no Chrome profile named '" + wanted + "' in "
                        + userDataDirectory + "; the profiles are: " + namesOf(profiles)));
    }

    /** Profile name as shown by Chrome -> directory holding it, for example "Work" -> "Profile 7". */
    private Map<String, String> profilesByName() {
        JsonNode profiles = readLocalState().path(PROFILES_NODE).path(PROFILE_NAMES_NODE);
        Map<String, String> byName = new LinkedHashMap<>();
        for (Iterator<Map.Entry<String, JsonNode>> it = profiles.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> profile = it.next();
            String name = profile.getValue().path(PROFILE_NAME_FIELD).asText("").strip();
            if (!name.isEmpty()) {
                byName.putIfAbsent(name, profile.getKey());
            }
        }
        if (byName.isEmpty()) {
            throw new ExportException("no Chrome profile found in " + localStateFile());
        }
        return byName;
    }

    private JsonNode readLocalState() {
        Path localState = localStateFile();
        if (!Files.isRegularFile(localState)) {
            throw new ExportException("cannot find the Chrome profiles: there is no " + localState
                    + ". Give the bookmarks file or the profile directory instead of a profile name");
        }
        try {
            return new ObjectMapper().readTree(localState.toFile());
        } catch (IOException e) {
            throw new ExportException("cannot read " + localState, e);
        }
    }

    private Path localStateFile() {
        return userDataDirectory.resolve(LOCAL_STATE_FILE);
    }

    private static String namesOf(Map<String, String> profiles) {
        List<String> names = new ArrayList<>(profiles.keySet());
        names.sort(Comparator.naturalOrder());
        return names.stream().collect(Collectors.joining(", "));
    }

    private static Path userDataDirectoryOfThisComputer() {
        Path home = Path.of(System.getProperty("user.home"));
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String localAppData = System.getenv("LOCALAPPDATA");
            return localAppData == null || localAppData.isBlank()
                    ? home.resolve(WINDOWS_USER_DATA)
                    : Path.of(localAppData, "Google", "Chrome", "User Data");
        }
        return home.resolve(os.contains("mac") ? MAC_USER_DATA : LINUX_USER_DATA);
    }
}
