# vellum-plugin-api

The contract for content-source plugins for the Vellum e-reader app: what a plugin says about itself, what it asks the
host to fetch, and what it reads from a fetched page. Package `com.geekinasuit.vellum.plugin`.

A source never fetches, never stores, and never sees another source's data. The host does the fetching, validates
everything a source returns, and draws every screen; a source only maps a site's pages into the typed model here.

## API version

This is plugin API version 2. A plugin declares the versions it works with (`ApiVersionRange`); the host speaks every
version from 1 to its newest and sends a plugin only what that plugin's version knows.

Version 2 adds typed author entries on a list (`ListedAuthor`, `WorksList.authors`); a host on version 1 is sent each
as a plain link. Two further terms need no version step, since a host from before them already handles them:
`Address.OnSite` (a page of the source's own site the host opens on the website, on the user's press; older hosts
show its link as plain text) and `WorksList.more` (where the rest of a section is; older hosts ignore it).

## Growth rules

1. A new kind of address or content is added as a new subtype; a host or plugin that doesn't know it treats it as
   absent.
2. A new field is added with a default, last in its constructor; the constructor before it is kept, hidden, so a
   plugin built against an earlier version still links. Data a newer peer has before there is a field for it travels
   in `Extras`. So the classes that can grow are plain classes, not data classes, whose generated `copy` and
   `componentN` would change with each new field. The exception is an identity whose fields never grow (`WorkId`, the
   `Address` kinds): those stay data classes.
3. An interface member added later has a default body, compiled as a Java default method, so a plugin class built
   before the member still runs. Build the contract with Java default methods for interfaces
   (`-jvm-default=no-compatibility`, or `-Xjvm-default=all` before Kotlin 2.2).

The contract needs Kotlin 1.9 or later (it uses `data object`).

## Platforms

The contract targets the JVM today, since plugins are Android apps. A few checks call the Java library at run time.
Each has a planned replacement for Kotlin Multiplatform: an `expect` declaration whose JVM `actual` keeps today's
behaviour, or a common Kotlin equivalent.

- URL parsing (`java.net.URI`): the checks on request and link URLs, and the host-only `toString` of `Address.OnSite`
  and `CourtesyLink`. Replacement: a small common parser for scheme, host and user info.
- The Unicode NFC check (`java.text.Normalizer`) on source and series names. Replacement: `expect`/`actual`.
- SHA-256 (`java.security.MessageDigest`) in `SourceIds.hashed`. Replacement: a common SHA-256.
- The character category check (`Character.getType`) on courtesy link labels. Replacement: the common `Char.category`.
- Read-only copies (`java.util.Collections.unmodifiable*`), which stop Java callers from changing a checked list.
  Replacement: a plain copy off the JVM.

The hidden constructors (growth rule 2) exist for JVM binary compatibility. Other targets start from the current
constructors.

## The terms

- `VellumPlugin`, `ContentSource`, `ApiVersionRange`: the installed unit and its sources.
- `SourceDescriptor`, `Capabilities`, `SectionTarget`, `RefScheme`, `SourceIds`: what a source says about itself, and
  how a plugin source's id is derived.
- `Address`, `WorkId`, `PartRef`: what a source can be asked for: a work, a part, a table of contents, a list of
  works, a page of its site.
- `Request`, `ReadyWhen`, `ReadyAfter`, `Fetched`: what to fetch and when a page counts as loaded.
- `ReadResult`, `Content`, `Part`, `PartKind`: what a page holds.
- `WorksList`, `Work`, `Link`, `ListedAuthor`, `Fact`, `Score`, `TocPage`, `TocEntry`: lists, works and their details.
- `CourtesyLink`: a link to the source's own commercial pages, shown quietly.
- `Extras`: namespaced strings a newer peer adds before the contract has a field for them, carried through untouched
  by peers that don't know them.

## License

0BSD. See `LICENSE`.
