package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ListControlSyntax;

/**
 * The buttons a window writes to turn, sort, filter and search the list it pages through.
 *
 * <p>The engine can sort, filter and search a paged list, and every window this plugin ships writes {@code
 * list-sort}, {@code list-filter}, {@code list-search}, {@code has-next} and {@code has-previous}. Nothing answered
 * any of them: uxmLib's basics register close, command, message, sound, perm and open, and no more. So the shop's
 * tabs, the gallery's sort and search, the hall's filters and the board's tabs were buttons that did nothing, and
 * the startup log said so thirty times where nobody read it.
 *
 * <p>These names are the window syntax's, not this plugin's, so they cannot carry the {@code plots:} space every
 * other name here does. They belong to the engine and the library should answer them; each is taken here only when
 * the library has not, so the release that answers them itself replaces these without stopping the plugin.
 */
public final class ListControls {

    static final String HAS_PREVIOUS = "has-previous";
    static final String HAS_NEXT = "has-next";

    private ListControls() {}

    public static void register(MenuBindings bindings) {
        Objects.requireNonNull(bindings, "bindings");
        answer(
                bindings,
                ListControlSyntax.SORT_ACTION,
                context -> ListControlSyntax.parseSort(context.arg())
                        .ifPresent(sort -> context.control().sortList(sort.listId(), sort.direction())));
        answer(
                bindings,
                ListControlSyntax.FILTER_ACTION,
                context -> ListControlSyntax.parseFilter(context.arg())
                        .ifPresent(
                                filter -> context.control().filterList(filter.listId(), filter.key(), filter.value())));
        answer(
                bindings,
                ListControlSyntax.SEARCH_ACTION,
                context -> ListControlSyntax.parseSearch(context.arg())
                        .ifPresent(search -> context.control().searchList(search.listId(), search.key())));
        ask(bindings, HAS_PREVIOUS, (context, arguments) -> context.page() > 0);
        ask(bindings, HAS_NEXT, (context, arguments) -> context.page() + 1 < context.pageCount());
    }

    private static void answer(MenuBindings bindings, String name, Consumer<MenuActionContext> action) {
        if (!bindings.actions().has(name)) {
            bindings.action(name, action);
        }
    }

    private static void ask(
            MenuBindings bindings, String name, BiPredicate<MenuContext, Map<String, String>> condition) {
        if (!bindings.conditions().has(name)) {
            bindings.condition(name, condition);
        }
    }
}
