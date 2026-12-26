# Paper 26.4 compatibility (0.1.2)

## Development dependencies

- Java 25; Paper API `26.4.1.build.90-beta` for production compilation and test execution.
- MockBukkit upstream upgrade PR [#1694](https://github.com/MockBukkit/MockBukkit/pull/1694), pinned at `cb6613273063bbcde78e5773d5d897b03bf79031`. Upstream CI passed at its declared 26.4.1 build 81-alpha. Its source is still unpublished.
- Gradle CLI property `-Ppaper.api.full-version=26.4.1.build.90-beta` is required by settings and shared by the root and included build. This overrides MockBukkit's upstream alpha compile pin and prevents a mixed Paper API test classpath. CI, release builds and local commands pass the same property. Replace the source checkout with a compatible published artifact when available.
- `plugin.yml` retains the 26.4 minimum API declaration because the runtime APIs used here existed in 26.4. The beta's intended live-test target is 26.4.1; 26.4 runtime behavior has not been independently verified. 26.3 is not supported by 0.1.2 (Frostbite requires 26.4).
- Before the stable release, pin the stable Paper API and verify the build and dependency compatibility.

## Scope

The existing [26.3 head audit](PAPER_26_3_HEAD_AUDIT.md) remains historical documentation. Existing head and variant mappings, drop rates, trophy metadata, commands and configuration schema are unchanged in this compatibility work. API regression tests cover the skull/profile, damage attribution, keyed variant, glint and particle contracts. Issue #50 adds Frostbite with a distinct sourced head, bringing the catalog to 90 mob types (6 native and 84 custom-textured), plus optional player heads. Issue #51 evaluated the Cold Sulfur Cube archetype and retained its canonical head: Blue Ice is reversible absorbed equipment, and neither pinned head source supplies a distinct Cold texture. See the [texture audit](HEAD_TEXTURE_SOURCES.md#issue-51-cold-sulfur-cube-evaluation-paper-264). Issues #52 and #53 implemented Prize Head effects and persistence fixes. Issue #60 completes the Beta 1 source-level compatibility follow-ups.

## Beta 1 follow-ups (issue #60)

- The Paper source comparison from build 64-alpha through the 26.4.1 beta source revealed no removed production method signatures used by pHeads. Existing player profiles, player-kill attribution, commands, and catalog remain unchanged.
- Paper installs captured skull block entities after the placement event. The listener now defers durable writes until the final skull exists, verifies material, custom name and custom profile, and invalidates pending writes on later accepted placements/breaks. Same-tick legitimate drops can restore from the pending item without generating extra items. Arbitrary external replacements with identical material/name/profile and removal paths without a reliable drop event cannot be distinguished by the public API; explosion restoration remains unsupported.
- Prize Head item and placed-block keys use the typed persistent data API without changing their original storage keys, primitive types, or versioned snapshot format.
- Known vanilla registry keys/identities preserve all existing variant texture mappings. Custom or unknown variants fall back to canonical heads.
- Natural Prize Head effects use a short-lived one-use spawn correlation token, stripped from the item on spawn and expired on the next tick. Effects are emitted only after a successful spawn is confirmed, not for other trophy spawns, cancelled, removed, or replaced items. If another plugin diverts a drop before its spawn, no burst is guaranteed. Skull glint remains subject to vanilla renderer limitations.

## Beta live-test focus

After publishing from dev, test actual floor and wall native/custom/variant Prize Head placement, immediate and repeated breaks, chunk reload and restart persistence, ordinary/creative/protected blocks, cancellation by protection plugins, natural prize bursts and glows, disabled effects, Frostbite/Sulfur Cube heads and player-kill attribution. Mock tests simulate these event sequences but do not substitute for the real server or client.

- [Paper 26.4.1 API](https://jd.papermc.io/paper/26.4.1/)
- [Paper source comparison](https://github.com/PaperMC/Paper/compare/fa1a15dc6d2ac96c1b37a608113a8c820e7ab8d6...2f41c8a75997fae4a1195aed684acedab2a017c4)
- [Paper placement/drop capture patch](https://github.com/PaperMC/Paper/commit/b7147929abeedb8609c44bfef76cdb0ea24cfe39)
