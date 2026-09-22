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
 *
 * <p><b>And the records are not all in the reader.</b> That was this fence's own hole and it cost a
 * setting. {@code reports.cooldown-seconds} was in the shipped file, read by {@code PluginSettings} into
 * {@code Reports.Rules}, documented in a comment that explained what it was for, and asked of nothing:
 * every report went through whatever the operator wrote. Both halves of {@code EverySettingIsShownTest}
 * were satisfied and so was the test above, because {@code Reports.Rules} is declared in
 * {@code Reports.java} and the test above only ever looked inside {@code PluginSettings.java}.
 *
 * <p>So the records the reader hands to somebody else are found the way everything else here is: off the
 * tree. Every {@code new Owner.Rules(} in the reader is a settings record, wherever it is declared, and
 * the next one somebody writes is demanded on the day they write it.
 *
 * <p><b>And a component is read off the record it belongs to, not by its name anywhere.</b> By name
 * alone was the first rule and it let two records with a component of the same name vouch for each
 * other. Three names are shared among the records the reader declares and six components sit behind
 * them: {@code Redstone.enabled} could have been deleted from every listener on the server and
 * {@code Bars.enabled} would have answered for it.
 *
 * <p>Two ways of reading count, because the plugin holds one of these two ways. A class that holds a
 * record directly, as a {@code Supplier<PluginSettings.Redstone>} or a field, writes the type down where
 * it does so, and the search is scoped to the files that name it. A class that does not goes through the
 * chain from the snapshot and writes the accessor down instead:
 * {@code settings.current().protection().redstone().enabled()}. Scoping on the type alone was tried and
 * it fails fifty four components that are read perfectly well, which is what the chain is for.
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

    /** One component of a record: what it is, and what it answers to. */
    private record Component(String type, String name) {}

    /** One settings record: what it carries, and the body that may carry it further. */
    private record Settings(String name, List<Component> components, String body) {

        /** Just the names, for the places that only need to know what to look for. */
        List<String> names() {
            List<String> found = new ArrayList<>();
            components.forEach(one -> found.add(one.name()));
            return found;
        }
    }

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
        return everySettingIn(file, name -> true);
    }

    /**
     * Every record in one file whose name the caller wants.
     *
     * <p>Named, because a class like {@code Reports} holds its settings record beside eight outcome
     * records, and an outcome is not a setting. Demanding those would be demanding that every refusal
     * this plugin can answer with is read by name somewhere, which is a different rule and not this one.
     */
    private static List<Settings> everySettingIn(Path file, java.util.function.Predicate<String> wanted)
            throws IOException {
        String code = codeOf(file);
        List<Settings> found = new ArrayList<>();
        Matcher record = RECORD.matcher(code);
        while (record.find()) {
            int open = code.indexOf('(', record.start());
            int close = code.indexOf(')', open);
            if (close < 0) {
                continue;
            }
            List<Component> components = new ArrayList<>();
            for (String written : code.substring(open + 1, close).split(",(?![^<>]*>)", -1)) {
                Matcher name = COMPONENT.matcher(written.strip());
                if (name.find()) {
                    components.add(new Component(typeOf(written.strip(), name.group(1)), name.group(1)));
                }
            }
            if (!components.isEmpty() && wanted.test(record.group(1))) {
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

    /**
     * The type a component is declared as, by its last word.
     *
     * <p>{@code PluginSettings.Redstone redstone} is a Redstone and {@code List<String> lines} is not a
     * record at all, which is the answer that matters: only a type that is itself a settings record gives
     * this guard an accessor to read a chain through.
     */
    private static String typeOf(String written, String name) {
        String before = written.substring(0, written.lastIndexOf(name)).strip();
        Matcher word = Pattern.compile("([A-Za-z0-9_]+)[>\\]]*$").matcher(before);
        return word.find() ? word.group(1) : before;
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
        List<Settings> settings = everySetting();
        Map<String, List<String>> accessors = accessorsOf(settings);

        for (Settings record : settings) {
            // A record whose own answers nobody asks for is a record that reaches nothing, whatever its
            // body does with its components. So the second chance is only a chance when the body itself
            // is read.
            boolean bodyIsRead = false;
            for (String method : methodsIn(record.body())) {
                bodyIsRead = bodyIsRead || reaches(code, record.name(), accessors, method);
            }
            for (String component : record.names()) {
                if (reaches(code, record.name(), accessors, component)) {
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
            for (String component : record.names()) {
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

    /**
     * How each settings record is reached from the one above it.
     *
     * <p>{@code Redstone} is what {@code Protection.redstone()} answers with, so a file that reads
     * {@code .redstone().enabled()} has read the redstone switch. {@code Snapshot} is the top of the tree
     * and nothing holds it, so its own accessor is written in: it is what {@code current()} answers with.
     */
    private static Map<String, List<String>> accessorsOf(List<Settings> settings) {
        Map<String, List<String>> found = new LinkedHashMap<>();
        found.put("Snapshot", new ArrayList<>(List.of("current")));
        List<String> names = named(settings);
        for (Settings record : settings) {
            for (Component component : record.components()) {
                if (names.contains(component.type())) {
                    found.computeIfAbsent(component.type(), one -> new ArrayList<>())
                            .add(component.name());
                }
            }
        }
        return found;
    }

    /**
     * Whether anything outside the reader reads {@code component} <b>off this record</b>.
     *
     * <p>By name alone was the old rule and two records with a component of the same name vouched for
     * each other under it. Three names are shared among these records and six components sit behind them:
     * {@code Redstone.enabled} could be deleted from every listener on the server and {@code Bars.enabled}
     * would have answered for it.
     *
     * <p>Two ways of reading count, because there are two ways the plugin holds one of these. A file that
     * names the type holds it directly, as a {@code Supplier<PluginSettings.Redstone>} or a field, and the
     * type is written down there. A file that does not goes through the chain from the snapshot, and then
     * the accessor is written down instead: {@code settings.current().protection().redstone().enabled()}.
     */
    private static boolean reaches(
            List<String> code, String record, Map<String, List<String>> accessors, String component) {
        Pattern named = Pattern.compile("\\b" + record + "\\b");
        for (String source : code) {
            if (!source.contains("." + component + "()")) {
                continue;
            }
            if (named.matcher(source).find()) {
                return true;
            }
            // The chain read with its whitespace gone, because the formatter breaks a long one across lines
            // wherever it likes. Until this did, the rating rules passed only because the same file named
            // their record for another reason; moving that other reason out left a chain written on three
            // lines that this could not see.
            String flat = source.replaceAll("\\s+", "");
            for (String accessor : accessors.getOrDefault(record, List.of())) {
                if (flat.contains("." + accessor + "()." + component + "()")) {
                    return true;
                }
            }
        }
        return false;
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

    /** A record the reader builds and somebody else declares: {@code new Reports.Rules(}. */
    private static final Pattern HANDED_OUT =
            Pattern.compile("new\\s+([A-Z][A-Za-z0-9]*)\\.([A-Z][A-Za-z0-9]*)\\s*\\(");

    /** One handed out record, with the class that declares it. */
    private record HandedOut(String owner, Settings record) {}

    /**
     * Every settings record the reader builds for somebody else to hold.
     *
     * <p>Read off the reader's own constructor calls, so the next one is covered on the day it is
     * written. The file it is declared in is found by its owner's name, which is how this tree is laid
     * out: one public type per file, named after it.
     */
    private static List<HandedOut> everySettingHandedOut() throws IOException {
        Map<String, Path> files = new LinkedHashMap<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            walking.filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> files.put(path.getFileName().toString(), path));
        }
        List<HandedOut> found = new ArrayList<>();
        Matcher built = HANDED_OUT.matcher(codeOf(READER));
        List<String> already = new ArrayList<>();
        while (built.find()) {
            String owner = built.group(1);
            String named = built.group(2);
            Path where = files.get(owner + ".java");
            if (where == null || already.contains(owner + "." + named)) {
                continue;
            }
            already.add(owner + "." + named);
            for (Settings one : everySettingIn(where, name -> name.equals(named))) {
                found.add(new HandedOut(owner, one));
            }
        }
        return found;
    }

    /**
     * The files that could be reading this record, which are the ones that name the class it belongs to.
     *
     * <p>Asked because a plain search for {@code .cooldown()} is answered by any record anywhere with a
     * component of that name. {@code Guestbook.Rules} and {@code Reports.Rules} both have a cooldown, and
     * the guestbook reading its own vouched for the reports one: the first version of this test passed
     * the very break it was written for.
     *
     * <p>Scoping this way works here and would not work above. A record the reader declares is reached
     * through {@code settings.current().something().value()} and no file names its type at all; a record
     * the reader hands out is held as a {@code Supplier<Owner.Rules>} by somebody, so the type is
     * written down where it is used.
     */
    private static List<String> whereverSees(String owner) throws IOException {
        Pattern named = Pattern.compile("\\b" + owner + "\\b");
        List<String> code = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(READER)) {
                    continue;
                }
                String source = codeOf(file);
                if (named.matcher(source).find()) {
                    code.add(source);
                }
            }
        }
        return code;
    }

    @Test
    @DisplayName("a setting the reader hands to another class reaches something as well")
    void everySettingHandedOutIsAskedFor() throws IOException {
        List<String> unread = new ArrayList<>();

        for (HandedOut handed : everySettingHandedOut()) {
            Settings record = handed.record();
            List<String> code = whereverSees(handed.owner());
            boolean bodyIsRead = askedFor(code, methodsIn(record.body()));
            for (String component : record.names()) {
                if (askedFor(code, List.of(component))
                        || (bodyIsRead && record.body().contains(component))) {
                    continue;
                }
                unread.add(handed.owner() + "." + record.name() + "." + component);
            }
        }

        // The hole this fence had, and it cost a setting. reports.cooldown-seconds was in the file, read
        // into Reports.Rules, explained in a comment, and asked of nothing, and every other fence in this
        // repository was satisfied because the record was declared one file away from where anybody was
        // looking.
        assertThat(unread)
                .describedAs("a settings record declared outside the reader is still a settings record,"
                        + " and a component nobody takes out of it is still a setting an operator can"
                        + " find, change, and watch do nothing")
                .isEmpty();
    }

    @Test
    @DisplayName("the records handed out are really found, so a clean pass is not an empty walk")
    void therecordsHandedOutAreFound() throws IOException {
        Map<String, List<String>> found = new LinkedHashMap<>();
        everySettingHandedOut()
                .forEach(one -> found.put(one.owner(), one.record().names()));

        assertThat(found)
                .describedAs("the reader builds several rules records for other classes to hold, so a walk"
                        + " that finds none has stopped working rather than found a plugin with none")
                .isNotEmpty();
        assertThat(found.get("Reports"))
                .describedAs("and the one that got away is among them, by the component that got away")
                .contains("cooldown");
        assertThat(found.get("Guestbook"))
                .describedAs("beside the other record with a component of the same name, which is why the"
                        + " search above is scoped to the class rather than done by name alone")
                .contains("cooldown");
    }

    @Test
    @DisplayName("more than one record has a component called the same thing, which is why reading is scoped")
    void morethanOneRecordSharesAName() throws IOException {
        Map<String, List<String>> owners = new LinkedHashMap<>();
        for (Settings record : everySetting()) {
            for (String component : record.names()) {
                owners.computeIfAbsent(component, one -> new ArrayList<>()).add(record.name());
            }
        }

        // The precondition the old rule quietly depended on and never had. If this list ever empties, the
        // scoping above stops earning its keep and somebody should be told rather than left to find it.
        assertThat(owners.get("enabled"))
                .describedAs("two records with a component of the same name vouch for each other under a"
                        + " search by name, so this is the shape the scoping exists for")
                .hasSizeGreaterThan(1);
        assertThat(owners.get("every")).hasSizeGreaterThan(1);
        assertThat(owners.get("plots")).hasSizeGreaterThan(1);
    }

    @Test
    @DisplayName("the reader really finds a setting, so a clean pass is not a reader that finds none")
    void thereaderFindsThem() throws IOException {
        Map<String, List<String>> found = new LinkedHashMap<>();
        everySetting().forEach(one -> found.put(one.name(), one.names()));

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
