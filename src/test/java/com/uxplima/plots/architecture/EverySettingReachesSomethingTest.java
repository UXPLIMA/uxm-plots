package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every setting an operator writes reaches something that acts on it.
 *
 * <p>There are three ways a setting can be a lie and this plugin has now met all three. A key the code
 * reads and no file shows is a setting nobody can find. A key a file shows and no code reads is a promise
 * the code does not keep. Both of those are already fenced, by {@code EverySettingIsShownTest}, in both
 * directions.
 *
 * <p>This is the third and it lives exactly in the gap between them. {@code cross-boundary.dispensers} was
 * in the shipped file and was read by {@code PluginSettings} into a field of a record, and both halves of
 * that fence were satisfied, and no listener had ever looked at the field. An operator could find the
 * setting, turn it off, and watch a dispenser go on emptying across a plot line for as long as the setting
 * had existed.
 *
 * <p>So a setting read into a record and never taken out of it is the same lie one step further along, and
 * the step is the one nothing else could see. Every component of every settings record is asked for by
 * something that is not the reader.
 *
 * <p>A line in the doctor does not count. Reporting a setting is not obeying it, and a switch that
 * appeared in a health check and nowhere else would satisfy a fence that only asked whether anybody had
 * ever mentioned it. That is not a hypothetical: it is how the first version of this guard passed a break
 * that took the dispenser switch back out.
 *
 * <p>The list of components is read off the records, so a setting added on a Tuesday is demanded on the
 * Tuesday and there is nothing for anybody to remember.
 */
final class EverySettingReachesSomethingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one class that turns the operator's file into objects. */
    private static final Path READER = MAIN.resolve(Path.of("adapter", "outbound", "PluginSettings.java"));

    /** A record declared in the reader: {@code public record Redstone(} or {@code record Look(}. */
    private static final Pattern RECORD = Pattern.compile("(?:public\\s+)?record\\s+([A-Z][A-Za-z]*)\\s*\\(");

    /** A method a record's body declares, by the name it answers to. */
    private static final Pattern METHOD =
            Pattern.compile("public\\s+[A-Za-z0-9_.<>,\\s\\[\\]]+\\s([a-z][A-Za-z0-9]*)\\s*\\(");

    /** A component of one: a type, a space, a name, then a comma or the closing bracket. */
    private static final Pattern COMPONENT =
            Pattern.compile("(?:[A-Za-z0-9_.<>,\\s\\[\\]?@]+?)\\s([a-z][A-Za-z0-9]*)\\s*(?:,|$)");

    /** Where the doctor's lines are written, which are reports and not acts. */
    private static final Path MODULE = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    private static String codeOf(Path file) throws IOException {
        String code = Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
        // The doctor is cut out of the composition root before anything is looked for in it. A setting
        // named only in a health line is a setting that is reported and never obeyed, which is the very
        // thing this guard exists to find: a dispenser switch that appeared in the doctor and nowhere
        // else would have passed this fence while doing nothing at all.
        return file.equals(MODULE) ? withoutTheDoctor(code) : code;
    }

    /** {@code healthChecks()}'s body, taken out by counting braces. */
    private static String withoutTheDoctor(String code) {
        int at = code.indexOf("healthChecks(");
        if (at < 0) {
            return code;
        }
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(0, open) + code.substring(index + 1);
                }
            }
        }
        return code;
    }

    /** One settings record: what it carries, and the body that may carry it further. */
    private record Settings(String name, List<String> components, String body) {}

    /**
     * Every settings record and the components it carries.
     *
     * <p>Read off the reader rather than listed here. A list would be right on the day somebody wrote it
     * and silently short on the day somebody added a setting, which is the only day it matters.
     */
    private static List<Settings> everySetting() throws IOException {
        return everySettingIn(READER);
    }

    /** The same, for any class that turns a file an operator writes into a record. */
    private static List<Settings> everySettingIn(Path file) throws IOException {
        String code = codeOf(file);
        List<Settings> found = new ArrayList<>();
        Matcher record = RECORD.matcher(code);
        while (record.find()) {
            int open = code.indexOf('(', record.start());
            int close = code.indexOf(')', open);
            if (close < 0) {
                continue;
            }
            List<String> components = new ArrayList<>();
            for (String written : code.substring(open + 1, close).split(",(?![^<>]*>)", -1)) {
                Matcher name = COMPONENT.matcher(written.strip());
                if (name.find()) {
                    components.add(name.group(1));
                }
            }
            if (!components.isEmpty()) {
                found.add(new Settings(
                        record.group(1), components, withoutCopies(bodyAfter(code, close), record.group(1))));
            }
        }
        assertThat(named(found))
                .describedAs("a reader that finds no settings record would let the test below pass by"
                        + " having nothing to demand, which is how a guard dies quietly")
                .isNotEmpty();
        return found;
    }

    private static List<String> named(List<Settings> found) {
        List<String> names = new ArrayList<>();
        found.forEach(one -> names.add(one.name()));
        return names;
    }

    /**
     * The record's own body, from the brace after its components to the one that closes it.
     *
     * <p>A component the record itself reads has reached something: {@code Network.transport} is what
     * {@code isSql()} answers with, and a list of effect lines is what {@code lines()} hands over as a
     * map. That is a setting doing its job one step further along, not a setting nobody uses.
     */
    private static String bodyAfter(String code, int close) {
        int open = code.indexOf('{', close);
        if (open < 0) {
            return "";
        }
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        return code.substring(open);
    }

    @Test
    @DisplayName("every setting is asked for by something that is not the reader")
    void everySettingIsAskedFor() throws IOException {
        List<String> code = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (!file.equals(READER)) {
                    code.add(codeOf(file));
                }
            }
        }
        List<String> unread = new ArrayList<>();

        for (Settings record : everySetting()) {
            // A record whose own answers nobody asks for is a record that reaches nothing, whatever its
            // body does with its components. So the second chance is only a chance when the body itself
            // is read.
            boolean bodyIsRead = askedFor(code, methodsIn(record.body()));
            for (String component : record.components()) {
                if (askedFor(code, List.of(component))) {
                    continue;
                }
                if (bodyIsRead && record.body().contains(component)) {
                    continue;
                }
                unread.add(record.name() + "." + component);
            }
        }

        assertThat(unread)
                .describedAs("a setting read into a record and never taken out of it is findable,"
                        + " documented, writable and obeyed by nobody. An operator turns it off and"
                        + " watches the behaviour they just forbade go on happening, with nothing"
                        + " anywhere saying why")
                .isEmpty();
    }

    @Test
    @DisplayName("every per world setting reaches something too")
    void everyWorldSettingIsAskedFor() throws IOException {
        Path spec = MAIN.resolve(Path.of("domain", "world", "PlotWorldSpec.java"));
        List<String> code = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (!file.equals(spec)) {
                    code.add(codeOf(file));
                }
            }
        }
        List<String> unread = new ArrayList<>();

        for (Settings record : everySettingIn(spec)) {
            boolean bodyIsRead = askedFor(code, methodsIn(record.body()));
            for (String component : record.components()) {
                if (askedFor(code, List.of(component))
                        || (bodyIsRead && record.body().contains(component))) {
                    continue;
                }
                unread.add(record.name() + "." + component);
            }
        }

        assertThat(unread)
                .describedAs("a world file is the other file an operator writes, and a line in it that"
                        + " reaches nothing is the same lie in a different folder")
                .isEmpty();
    }

    /**
     * The body with its own copy calls taken out.
     *
     * <p>A record that can make a changed copy of itself names every component it has inside that one
     * call, and none of those namings is a reading: {@code withShape} hands eleven values straight back
     * to the constructor without looking at one of them. Counting those would mean every component of
     * every record with a copy method passed this fence for free, which is a fence that cannot fail.
     */
    private static String withoutCopies(String body, String name) {
        String left = body;
        String call = "new " + name + "(";
        int at = left.indexOf(call);
        while (at >= 0) {
            int open = left.indexOf('(', at);
            int depth = 0;
            int end = left.length();
            for (int index = open; index < left.length(); index++) {
                char character = left.charAt(index);
                if (character == '(') {
                    depth++;
                } else if (character == ')') {
                    depth--;
                    if (depth == 0) {
                        end = index + 1;
                        break;
                    }
                }
            }
            left = left.substring(0, at) + left.substring(end);
            at = left.indexOf(call);
        }
        return left;
    }

    /** Whether anything outside the reader asks for one of these by name. */
    private static boolean askedFor(List<String> code, List<String> names) {
        for (String name : names) {
            for (String source : code) {
                if (source.contains("." + name + "()")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The methods a record's body declares, which are the other ways its components reach anybody. */
    private static List<String> methodsIn(String body) {
        List<String> names = new ArrayList<>();
        Matcher method = METHOD.matcher(body);
        while (method.find()) {
            names.add(method.group(1));
        }
        return names;
    }

    @Test
    @DisplayName("the reader really finds a setting, so a clean pass is not a reader that finds none")
    void thereaderFindsThem() throws IOException {
        Map<String, List<String>> found = new LinkedHashMap<>();
        everySetting().forEach(one -> found.put(one.name(), one.components()));

        assertThat(found.get("Redstone"))
                .describedAs("if the component reader stopped working, every setting would read as"
                        + " unlisted and the test above would pass with nothing checked")
                .contains("enabled", "changesPerSecond", "pause");
        assertThat(found.get("CrossBoundary")).contains("dispensers", "doors", "projectiles");
        assertThat(found.get("Network"))
                .describedAs("and a component the record answers for itself is still a component")
                .contains("transport");
        assertThat(named(everySettingIn(MAIN.resolve(Path.of("domain", "world", "PlotWorldSpec.java")))))
                .describedAs("the per world settings are read by the same machinery, so it has to find" + " them too")
                .contains("PlotWorldSpec");
    }
}
