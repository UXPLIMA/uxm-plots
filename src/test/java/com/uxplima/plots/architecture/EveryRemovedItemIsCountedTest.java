package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Fails when an inventory is asked to give something up and the answer is thrown away.
 *
 * <p>{@code removeItem} hands back what it could not find, and that is the only way to know a payment fell short.
 * The item currency asked for plain diamonds and never read the answer, so diamonds renamed on an anvil counted as
 * money and paid for everything while nothing left the pocket. A call whose whole statement is the call reads
 * nothing; one that is assigned, returned or read further along is counted.
 *
 * <p>The source is read rather than the bytecode, for the reason the other source guards give: whether a result
 * is used is a fact about the statement, and the statement is only in the source.
 */
final class EveryRemovedItemIsCountedTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("//[^\\n]*");
    private static final Pattern STATEMENT_ENDS = Pattern.compile("[;{}]");
    private static final String CALL = ".removeItem(";

    @Test
    @DisplayName("every removeItem answer is read")
    void everyAnswerIsRead() throws IOException {
        List<String> ignored = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                for (String statement : unread(Files.readString(file, StandardCharsets.UTF_8))) {
                    ignored.add(file.getFileName() + ": " + statement);
                }
            }
        }

        assertThat(ignored)
                .describedAs("read what removeItem could not find, and put back or refuse when it is not empty")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan sees a thrown-away answer over two lines, and passes one that is read")
    void theScanCanSeeOne() {
        String source = """
                // pockets.removeItem(stack); in a comment is not a call
                pockets
                        .removeItem(new ItemStack(material, wanted));
                int missing = pockets.removeItem(stack).values().stream().mapToInt(ItemStack::getAmount).sum();
                pockets.removeItem(stack).values().forEach(left -> give(left));
                return pockets.removeItem(stack).isEmpty();
                """;

        assertThat(unread(source)).singleElement().asString().contains("new ItemStack(material, wanted)");
    }

    /** Every statement in a source that calls removeItem and does nothing with what it answers. */
    private static List<String> unread(String source) {
        String code = LINE_COMMENT
                .matcher(BLOCK_COMMENT.matcher(source).replaceAll(" "))
                .replaceAll(" ");
        List<String> found = new ArrayList<>();
        for (String piece : STATEMENT_ENDS.splitAsStream(code).toList()) {
            String statement = piece.replaceAll("\\s+", " ").trim();
            int call = statement.lastIndexOf(CALL);
            if (call < 0
                    || statement.startsWith("return ")
                    || statement.substring(0, call).contains("=")) {
                continue;
            }
            int close = closing(statement, call + CALL.length() - 1);
            if (close >= 0 && statement.substring(close + 1).isBlank()) {
                found.add(statement);
            }
        }
        return found;
    }

    /** Where the bracket opened at {@code open} closes, or minus one when it never does. */
    private static int closing(String text, int open) {
        int depth = 0;
        for (int index = open; index < text.length(); index++) {
            char at = text.charAt(index);
            if (at == '(') {
                depth++;
            } else if (at == ')') {
                depth--;
                if (depth == 0) {
                    return index;
                }
            }
        }
        return -1;
    }
}
