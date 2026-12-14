# Paper 26.4 compatibility (0.1.2)

## Development dependencies

- Java 25; Paper API `26.4.build.64-alpha` for both production compilation and tests.
- MockBukkit upstream upgrade PR [#1694](https://github.com/MockBukkit/MockBukkit/pull/1694), pinned at `0be79e60abe7aff020ddda097034a3119e835ad2`. Its project properties target the same Paper API build. Upstream build checks passed for this revision, but the 26.4 upgrade is still a draft and not a published artifact.
- The temporary Gradle composite build keeps the existing MockBukkit tests on the matching 26.4 API rather than mixing a 26.3 implementation with 26.4 classes. CI and release workflows fetch the exact revision. This is a test dependency only.
- Build 67-alpha was available at the time of this migration. Build 64-alpha is deliberately selected to match the pinned MockBukkit source. Replace the source checkout with a published compatible MockBukkit artifact and pin a stable Paper API build before stable release.

## Scope

The existing [26.3 head audit](PAPER_26_3_HEAD_AUDIT.md) remains historical documentation. Existing head and variant mappings, drop rates, trophy metadata, commands and configuration schema are unchanged in this compatibility work. API regression tests cover the skull/profile, damage attribution, keyed variant, glint and particle contracts. Issue #50 adds Frostbite with a distinct sourced head, bringing the catalog to 90 mob types (6 native and 84 custom-textured), plus optional player heads. Issue #51 evaluated the Cold Sulfur Cube archetype and retained its canonical head: Blue Ice is reversible absorbed equipment, and neither pinned head source supplies a distinct Cold texture. See the [texture audit](HEAD_TEXTURE_SOURCES.md#issue-51-cold-sulfur-cube-evaluation-paper-264). Issues #52 and #53 track Prize Head effects and persistence bugs.

Paper API: https://jd.papermc.io/paper/26.4/
