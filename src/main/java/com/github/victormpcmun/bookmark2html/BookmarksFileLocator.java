package com.github.victormpcmun.bookmark2html;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Finds the Chrome bookmarks file among several candidates separated by ';', taking the first one
 * that exists. Chrome has changed where it keeps bookmarks (Bookmarks, AccountBookmarks...), so
 * listing every possible location keeps working whatever the Chrome version.
 * <p>
 * A candidate may be the bookmarks file itself, a profile directory, or the name a profile shows in
 * Chrome ("Work"), which is looked up among the profiles of this computer. A profile, given
 * either way, stands for the bookmarks files inside its directory, newest naming first.
 */
final class BookmarksFileLocator {

    static final String CANDIDATE_SEPARATOR = ";";

    /** Recent Chrome versions keep the bookmarks of the Google account in AccountBookmarks; older ones in Bookmarks. */
    private static final List<String> BOOKMARKS_FILES = List.of("AccountBookmarks", "Bookmarks");

    private BookmarksFileLocator() {
    }

    static Path firstExisting(String candidates) {
        return firstExisting(candidates, ChromeProfiles.ofThisComputer());
    }

    static Path firstExisting(String candidates, ChromeProfiles profiles) {
        List<Path> paths = candidatePaths(candidates, profiles);
        if (paths.isEmpty()) {
            throw new ExportException("no Chrome bookmarks file given");
        }
        return paths.stream()
                .filter(Files::isRegularFile)
                .findFirst()
                .orElseThrow(() -> new ExportException("no Chrome bookmarks file found, tried: " + joined(paths)));
    }

    private static List<Path> candidatePaths(String candidates, ChromeProfiles profiles) {
        return Arrays.stream(candidates.split(CANDIDATE_SEPARATOR))
                .map(String::strip)
                .filter(candidate -> !candidate.isEmpty())
                .map(candidate -> directoryOrFileOf(candidate, profiles))
                .flatMap(path -> bookmarksFilesOf(path).stream())
                .toList();
    }

    private static Path directoryOrFileOf(String candidate, ChromeProfiles profiles) {
        return isProfileName(candidate) ? profiles.directoryOf(candidate) : pathOf(candidate);
    }

    /**
     * A candidate with no directory separator in it, naming nothing that exists, is meant as the
     * name of a profile. Anything holding a separator is a path, so a mistyped path keeps failing
     * as a path, listing what was tried, instead of being taken for a profile name.
     */
    private static boolean isProfileName(String candidate) {
        if (candidate.contains("/") || candidate.contains("\\")) {
            return false;
        }
        try {
            return !Files.exists(Path.of(candidate));
        } catch (InvalidPathException e) {
            return true;
        }
    }

    private static List<Path> bookmarksFilesOf(Path path) {
        if (!Files.isDirectory(path)) {
            return List.of(path);
        }
        return BOOKMARKS_FILES.stream().map(path::resolve).toList();
    }

    private static Path pathOf(String candidate) {
        try {
            return Path.of(candidate);
        } catch (InvalidPathException e) {
            throw new ExportException("invalid path: '" + candidate + "'", e);
        }
    }

    private static String joined(List<Path> paths) {
        return paths.stream().map(Path::toString).collect(Collectors.joining(CANDIDATE_SEPARATOR + " "));
    }
}
