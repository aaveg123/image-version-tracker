package com.aaveg.image_tracker.docker;

import java.util.List;
import java.util.regex.Pattern;

/** Parses the supported Docker repository[:tag] or repository@sha256:digest syntax. */
public record ImageReference(String repository, String tag, String digest) {
    private static final Pattern PATH = Pattern.compile("[a-z0-9]+(?:(?:[._]|__|-+)[a-z0-9]+)*");
    private static final Pattern HOST = Pattern.compile("[a-z0-9]+(?:[.-][a-z0-9]+)*(?::[0-9]{1,5})?");
    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}");
    private static final Pattern DIGEST = Pattern.compile("sha256:[a-f0-9]{64}");

    public static ImageReference parse(String input) {
        if (input == null || input.isBlank()) throw new IllegalArgumentException("Docker image reference must not be blank");
        String ref = input.trim();
        if (ref.length() > 500 || ref.chars().anyMatch(Character::isWhitespace)) throw invalid();
        String[] at = ref.split("@", -1);
        if (at.length > 2 || (at.length == 2 && !DIGEST.matcher(at[1]).matches())) throw invalid();
        String name = at[0];
        int colon = name.lastIndexOf(':');
        int slash = name.lastIndexOf('/');
        String tag = colon > slash ? name.substring(colon + 1) : null;
        if (tag != null) {
            if (!TAG.matcher(tag).matches()) throw invalid();
            name = name.substring(0, colon);
        }
        String[] parts = name.split("/", -1);
        boolean registry = parts.length > 1 && isRegistry(parts[0]);
        if (registry && !HOST.matcher(parts[0]).matches()) throw invalid();
        for (int i = registry ? 1 : 0; i < parts.length; i++) {
            if (!PATH.matcher(parts[i]).matches()) throw invalid();
        }
        // Docker supports tag+digest; the digest is authoritative for pull and inspection.
        return new ImageReference(name, tag == null && at.length == 1 ? "latest" : tag,
                at.length == 2 ? at[1] : null);
    }

    private static boolean isRegistry(String first) {
        return first.contains(".") || first.contains(":") || first.equals("localhost");
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid Docker image reference; expected repository[:tag] or repository@sha256:digest");
    }

    public String pullSelector() { return digest != null ? digest : tag; }
    public String inspectReference() { return repository + (digest != null ? "@" + digest : ":" + tag); }
    public String recordedTag() { return tag != null ? tag : "digest"; }

    /** Match the requested repository, not an unrelated alias returned by Docker. */
    public String matchingRepoDigest(List<String> values) {
        if (values == null) return null;
        String canonical = canonicalRepository(repository);
        var matches = values.stream().filter(value -> value != null && value.contains("@"))
                .filter(value -> canonicalRepository(value.substring(0, value.indexOf('@'))).equals(canonical))
                .filter(value -> DIGEST.matcher(value.substring(value.indexOf('@') + 1)).matches())
                .filter(value -> digest == null || value.endsWith("@" + digest))
                .distinct().sorted().toList();
        // Multiple distinct digests for one repository are ambiguous: use the image ID instead.
        if (matches.isEmpty()) return null;
        String firstDigest = matches.getFirst().split("@", 2)[1];
        return matches.stream().allMatch(value -> value.endsWith("@" + firstDigest)) ? matches.getFirst() : null;
    }

    private static String canonicalRepository(String name) {
        int slash = name.indexOf('/');
        String first = slash < 0 ? name : name.substring(0, slash);
        if (slash < 0 || !isRegistry(first)) name = "docker.io/" + name;
        else if (first.equals("index.docker.io") || first.equals("registry-1.docker.io")) name = "docker.io" + name.substring(slash);
        if (name.startsWith("docker.io/") && !name.substring(10).contains("/")) name = "docker.io/library/" + name.substring(10);
        return name;
    }
}
