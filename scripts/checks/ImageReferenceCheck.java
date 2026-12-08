import com.aaveg.image_tracker.docker.ImageReference;
import java.util.List;
import java.util.Objects;

/** Dependency-free checks of actual production parser; run with scripts/check-core.sh. */
public class ImageReferenceCheck {
    private static int checks;
    private static final String A = "sha256:" + "a".repeat(64);
    private static final String B = "sha256:" + "b".repeat(64);
    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
        checks++;
    }
    private static void invalid(String ref) {
        try { ImageReference.parse(ref); } catch (IllegalArgumentException expected) { checks++; return; }
        throw new AssertionError("Accepted invalid reference: " + ref);
    }
    public static void main(String[] args) {
        var ubuntu = ImageReference.parse(" ubuntu ");
        eq("ubuntu", ubuntu.repository()); eq("latest", ubuntu.tag());
        eq("ubuntu:latest", ubuntu.inspectReference());
        var registry = ImageReference.parse("localhost:5000/team/app:v1.2");
        eq("localhost:5000/team/app", registry.repository()); eq("v1.2", registry.pullSelector());
        var pinned = ImageReference.parse("alpine@" + A);
        eq(A, pinned.pullSelector()); eq("digest", pinned.recordedTag()); eq("alpine@" + A, pinned.inspectReference());
        var both = ImageReference.parse("alpine:3@" + A);
        eq("3", both.recordedTag()); eq(A, both.pullSelector());
        eq("docker.io/library/ubuntu@"+A, ubuntu.matchingRepoDigest(List.of("other@"+B,"docker.io/library/ubuntu@"+A)));
        eq("ubuntu@"+A, ubuntu.matchingRepoDigest(List.of("ubuntu@"+A)));
        eq(null, ubuntu.matchingRepoDigest(List.of("other@"+A)));
        eq(null, ubuntu.matchingRepoDigest(List.of("ubuntu@"+A,"ubuntu@"+B)));
        eq(null, ubuntu.matchingRepoDigest(null));
        eq(null, pinned.matchingRepoDigest(List.of("alpine@"+B)));
        eq("alpine@"+A, pinned.matchingRepoDigest(List.of("alpine@"+B,"alpine@"+A)));
        eq("myorg/my-app", ImageReference.parse("myorg/my-app:V2").repository());
        eq("v", ImageReference.parse("ghcr.io/myorg/my__app:v").tag());
        for (String input : new String[]{null,"", "  ","ubuntu latest","https://ubuntu","Ubuntu","ubuntu:","/ubuntu","ubuntu/","a//b","ubuntu@bad","ubuntu@@"+A,"ubuntu:bad tag","-bad","ubuntu:"+"a".repeat(129),"a".repeat(501)}) invalid(input);
        System.out.println("PASS: " + checks + " production image-reference assertions");
    }
}
