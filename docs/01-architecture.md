# 1. Architecture

Hexagonal, with ports and adapters. The shape is the same in every UXPLIMA plugin, whatever
its size, so a person who knows one plugin knows all of them.

## 1.1 The layers

```
adapter/inbound/**     a command, a listener, a GUI click arrives here
        │
        ▼
application/**         a use case orchestrates the domain through a port
        │
        ▼
domain/**              pure Java: the rules, the value objects, the facts
        ▲
        │
application/port/**    the application declares what it needs
        ▲
        │
adapter/outbound/**    an adapter implements it against the server or a database
```

The arrows all point inward. The domain depends on nothing. The application depends on the
domain. An adapter depends on both, and nothing depends on an adapter.

## 1.2 The package tree

```
com.uxplima.template/
├── bootstrap/
│   ├── TemplatePlugin.java     the JavaPlugin shell, lifecycle only
│   └── PluginModule.java       the composition root, the only holder of JavaPlugin
├── domain/
│   ├── ExampleName.java        a value object that refuses an invalid value
│   └── event/
│       └── ExampleEvent.java   a sealed family of facts, each one a record
├── application/
│   ├── CreateExample.java      one use case, one outcome type
│   ├── message/Keys.java       every string a player can see
│   └── port/
│       └── ExampleRepository.java
└── adapter/
    ├── inbound/
    │   ├── command/            Brigadier through the uxmLib annotation DSL
    │   ├── gui/                menus
    │   └── listener/           Bukkit events
    └── outbound/
        ├── InMemoryExampleRepository.java
        └── PluginSettings.java  the typed view of config.conf
```

## 1.3 Why the domain holds no server type

A rule that names `org.bukkit` can only be tested with a server. A rule that names nothing
but Java can be tested with plain JUnit, in milliseconds, with a fake. That is the whole
return on the separation, and `domainHasNoServerTypes` is what keeps it true.

## 1.4 The fences

`src/test/java/com/uxplima/template/architecture/` holds them.

| Guard | What it stops |
|-------|---------------|
| `domainHasNoServerTypes` | Bukkit, Paper, Kyori or SLF4J inside `domain/` |
| `applicationHasNoServerTypes` | the same inside `application/` |
| `onlyBootstrapHoldsTheJavaPlugin` | `JavaPlugin` becoming a service locator |
| `nothingUsesBukkitScheduler` | a schedule that Folia cannot run |
| `nothingStartsItsOwnThread` | a `BukkitRunnable` that outlives a reload |
| `nothingImplementsLegacyCommandHandlers` | a second argument grammar next to Brigadier |
| `nothingUsesLegacyChatColour` | a colour code that cannot carry a hover or a click |
| `NoInlineTextTest` | a visible string that cannot be translated |

Prove a fence before you trust it. See `docs/05-testing.md` 5.4.

## 1.5 Concurrency

Every schedule goes through the uxmLib `Scheduler` port, which maps onto Paper's global,
region, entity and async schedulers. The plugin therefore runs unchanged on Folia.

State keyed by a player is a `ConcurrentHashMap` that holds an immutable value, mutated
only through `compute` or `computeIfAbsent`. A read followed by a write on a plain map is
a race as soon as two region threads touch the same player.

Configuration is read into a record and swapped in as one reference. A reader never sees a
half-applied reload.
