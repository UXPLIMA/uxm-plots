package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A button in a slot the list pages through is found, and a tile shown only when the list is empty is not.
 *
 * <p>Nine "nothing here" tiles were reported every start as buttons a page turn writes over. A page cannot write over
 * a tile that is only drawn while there is no page. The same report hid the one real case among them: the shop's
 * six tabs sat inside its shelf.
 */
final class WindowsOverwrittenTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("an unconditional button or one under any other condition is buried, an empty tile is not")
    void onlyTheRealCasesAreFound() throws IOException {
        Files.createDirectories(folder.resolve("menus"));
        Files.writeString(folder.resolve("menus").resolve("probe.conf"), """
                title = "probe"
                rows = 6
                items {
                  shelf {
                    slots = ["0-35"]
                    priority = 5
                    list {
                      source = "plots:probe"
                      template { material = "PAPER", name = " " }
                    }
                  }
                  empty {
                    slot = 22
                    priority = 10
                    material = "COBWEB"
                    name = " "
                    view = ["plots:probe-empty"]
                  }
                  tab {
                    slot = 30
                    priority = 10
                    material = "STONE"
                    name = " "
                  }
                  sometimes {
                    slot = 31
                    priority = 10
                    material = "STONE"
                    name = " "
                    view = ["plots:probe-buyable"]
                  }
                  below {
                    slot = 40
                    priority = 10
                    material = "STONE"
                    name = " "
                  }
                }
                """, StandardCharsets.UTF_8);
        MenuSpec spec = MenuSpecs.loadOrBundled("menus/probe.conf", folder, 6, Log.of(Logger.getAnonymousLogger()));

        assertThat(Windows.overwritten(spec))
                .describedAs("the tab and the conditional button are drawn over by a second page, the empty tile"
                        + " is only drawn when there is no page, and the one below the shelf is out of its way")
                .containsExactlyInAnyOrder("tab", "sometimes");
    }
}
