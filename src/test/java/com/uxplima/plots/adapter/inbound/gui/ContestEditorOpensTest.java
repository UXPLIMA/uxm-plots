package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.adapter.outbound.EditorLayouts;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.ContestSheet;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

/**
 * The contest editor opens on the contest the plugin ships.
 *
 * <p>It did not. That contest names no pool of ground, so it has one entry mode, and the editor drew the mode as a
 * toggle, which refuses to be built with a single state. The throw took the whole editor down: {@code /contest
 * edit example} opened nothing on a real server, and only a console trace said why.
 */
final class ContestEditorOpensTest {

    @TempDir
    Path folder;

    private final List<String> problems = new ArrayList<>();

    private ContestEditor editor;

    @BeforeEach
    void setUp() throws IOException {
        MockBukkit.mock();
        Path contests = folder.resolve("contests");
        Files.createDirectories(contests);
        Files.copy(Path.of("src", "main", "resources", "contests", "example.conf"), contests.resolve("example.conf"));
        editor = new ContestEditor(
                Mockito.mock(Menus.class),
                Mockito.mock(com.uxplima.uxmlib.gui.GuiText.class),
                new ContestFiles(contests, ZoneId.of("UTC"), problems::add),
                new ContestSheet(contests, problems::add),
                new EditorLayouts(folder, problems::add),
                Mockito.mock(com.uxplima.uxmlib.menu.property.CatalogTextPrompt.class),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the shipped contest, which names no pool of ground, gets its buttons and an entry mode among them")
    void theShippedContestOpens() {
        assertThat(problems).describedAs("the shipped contest reads cleanly").isEmpty();

        assertThatCode(() -> editor.buttonsOf("example")).doesNotThrowAnyException();
        assertThat(editor.buttonsOf("example"))
                .extracting(EditableProperty::label)
                .contains(Keys.CONTEST_EDITOR_ENTRY_MODE.path());
    }
}
