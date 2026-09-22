# The guestbook filter hook

Requirement 44 asks for three things an operator decides about a guestbook note: the length, the
cooldown and the word filter hook. The first two were settings and were here. The third is not a
setting and was not here, and the difference is worth writing down because it is the difference
between the two halves of the canon's paragraph about shared behaviour.

A word **list** is the operator writing down words they will not have. It belongs in this plugin, it
is in `config.conf`, and it has been there since the guestbook was written.

A word **filter** is somebody else's plugin. Every server of any size runs one. It knows things this
plugin never will, it is kept up to date by whoever's job that is, and it already reads every line of
chat on the server. A plot plugin shipping its own opinion of language would be a second filter
disagreeing with the first, and the one people notice is whichever lets something through.

So the hook is the canon's second answer, written out: one plugin publishes a thing and another reads
it **if it happens to be there**, through a service registration, never a dependency and never a load
order. Nothing in the hook knows a word.

## Registering one

Implement `com.uxplima.plots.application.port.NoteFilter` and register it with the server's service
manager. uxmPlots looks it up on every note, so a plugin that enables after uxmPlots is still found
and one that is reloaded is found again.

```java
getServer().getServicesManager().register(
        NoteFilter.class,
        note -> yourFilter.clean(note),      // Optional.empty() to refuse it outright
        this,
        ServicePriority.Normal);
```

The answer is the note **as it should be written**. Handing back a different string is cleaning;
handing back nothing is refusing. One contract covers both, because a contract with a separate yes and
a separate rewrite is two calls and one of them gets forgotten.

`/plot admin doctor` says which plugin is filtering, or that nothing is. An operator who installed a
filter and sees nothing there has installed it and it is not registering itself, and there is no other
way to find that out short of typing something rude on somebody's plot.

## The two things worth knowing

**It runs on the thread the note arrived on, and it is somebody else's code.** A filter that goes to a
web service holds that thread for as long as it takes. That is the price of a hook and there is no
version of it that is not.

**What comes back is what is kept.** The defect this hook can have is one line long and both lines
compile: ask the filter, then write what the visitor typed. The filter is called, a log shows it
called, a refusal still refuses, and cleaning silently does nothing at all. The rude word is in the
book and the filter has reported taking it out. `AFilteredNoteIsTheOneThatIsKeptTest` reads which
variable goes into the note, because that is the only place the two versions differ.
