package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.adapter.outbound.snapshot.TemplateFiles;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * Putting a kept layout down on a plot, and keeping one.
 *
 * <p>The layout goes down only once the plot's picture is on the disk, so a template laid over a build that
 * could not be photographed lays nothing; a layout nobody kept is answered by name; and a name a file could not
 * be kept under is refused before any block is read.
 */
final class PlotTemplatesTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final PlotSnapshots snapshots = Mockito.mock(PlotSnapshots.class);

    @TempDir
    Path folder;

    private boolean pictureWritten = true;
    private PlayerMock owner;
    private TemplateFiles files;
    private PlotTemplates templates;

    @BeforeEach
    void setUp() throws java.io.IOException {
        owner = MockBukkit.mock().addPlayer();
        files = new TemplateFiles(folder);
        files.save("cottage", plot, layout(), Instant.EPOCH);
        Mockito.doAnswer(asked -> {
                    ((Runnable) asked.getArgument(pictureWritten ? 2 : 3)).run();
                    return null;
                })
                .when(snapshots)
                .takeQuietly(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        templates = new PlotTemplates(
                files,
                snapshots,
                operations,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                Clock.systemUTC(),
                NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a kept layout goes down once the plot's picture is written, and not when it failed")
    void aLayoutWaitsForThePicture() {
        templates.apply(owner, plot, SPEC, "cottage");
        pictureWritten = false;
        templates.apply(owner, plot, SPEC, "cottage");

        Mockito.verify(operations, Mockito.times(1))
                .show(Mockito.eq(plot), Mockito.eq(SPEC), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a layout nobody kept is answered by name, and nothing is photographed or laid")
    void anUnknownLayoutLaysNothing() {
        templates.apply(owner, plot, SPEC, "castle");

        Mockito.verifyNoInteractions(snapshots);
        Mockito.verify(operations, Mockito.never()).show(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        assertThat(said()).contains("castle");
    }

    @Test
    @DisplayName("a name a file could not be kept under is refused before any block is read")
    void aBadNameIsRefused() {
        templates.save(owner, plot, SPEC, "../../server.properties");

        Mockito.verify(operations, Mockito.never())
                .snapshot(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    private String said() {
        StringBuilder all = new StringBuilder();
        for (String line = owner.nextMessage(); line != null; line = owner.nextMessage()) {
            all.append(line).append('\n');
        }
        return all.toString();
    }

    private static BlockSnapshot layout() {
        SnapshotBuilder builder = new SnapshotBuilder(new PlotBounds(0, 0, 1, 1), 0, 0);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("STONE");
        }
        return builder.build();
    }
}
