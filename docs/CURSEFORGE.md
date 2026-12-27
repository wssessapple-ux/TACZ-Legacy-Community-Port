# TACZ-Legacy-Community-Port

> An **unofficial community port** of TaCZ to **Minecraft 1.12.2 (Forge)**, based on KasumiNova's open-source code, maintained by wssessapple-ux.
>
> The original author Hikari_Nova has stepped back from the 1.12.2 scene and agreed to hand maintenance over to the community. This is a community handover — **not** an official endorsement, copyright transfer, or commercial authorization.

📥 **Latest release:** **0.9.1-Beta** (available right here on CurseForge)
📦 Source & dev builds: [GitHub](https://github.com/wssessapple-ux/TACZ-Legacy-Community-Port)
📺 Bilibili: [space.bilibili.com/1359316270](https://space.bilibili.com/1359316270)
📖 MC百科: [mcmod.cn/class/32682](https://www.mcmod.cn/class/32682.html)

> ⏸️ **Temporary hold (2026-12-25):** New releases and code updates are paused for a while due to studies and a dev-machine outage; ETA to resume is TBD. The 0.9.1-Beta build stays fully playable. Keep leaving bug reports in GitHub Issues / Discussions; fixes will continue when work resumes.

## Version & Build

- **Game:** Minecraft 1.12.2 (Forge `14.23.5.2847`)
- **Mod:** 0.9.1-Beta (Unofficial, public beta)
- **Java:** Java 8
- **Localization:** Simplified Chinese, Traditional Chinese and English are fully tested in-game; 20 more languages are translated and pending native review.

## What's New in 0.9.1-Beta

- **Settings screen & creative tab refresh:** cold-blue frosted panel styling, grouped highlight bars, long-list scrolling and line spacing. The TaCZ creative tab now has a pack-group sidebar that filters by namespace, auto-hides when no third-party pack is present, and resolves pack names through the local language files.
- **HUD ammo card:** reworked into snapshot / layout / render layers; the 2D side silhouette is replaced by a 3D gun preview; attachment slots show state (installed / empty / unavailable); card size tightened so it no longer blocks other HUD.
- **PlayerAnimator bundled in:** the third-person animation layer is compiled into this mod — no separate external jar required. The crawl state machine, remote sync and third-person worn-gun rendering are in; remote aiming / bolt / sprint / reload broadcast tick by tick.
- **Ballistics, combat, optics:** fixed the fire-path projectile-speed units, attachment speed and global multipliers (normal + script paths); multipart entities (e.g. Ender Dragon) no longer keep invulnerability frames and can be swept; ocular written / multiple / illuminated nodes are better tolerated. The hip-fire reticle static-bake attempt was reverted due to a transparent black-block issue; hip-fire marks are still not shown (see Known Issues).
- **Lazy audio decoding:** OpenAL now decodes sounds on demand instead of preloading every OGG up front, so first launch is no longer blocked by a full warm-up; cross-pack namespace fallbacks and upstream default-sound fallbacks added.
- **Robustness & fault tolerance:** gun-pack JSON reads null / non-primitive fields safely (no `JsonNull` ClassCastException crash); optional render layers (lumenized / ctm / codechickenlib) are compile-time soft dependencies, so a bare install stays isolated and does not crash.

## Core Features (0.9.0 and earlier)

- **UGC data-driven item layer:** melee / throwable / consumable items defined by gun-pack JSON, plus a remote detonator handoff chain; multiplayer sync packets registered; gun smith table materials support `partial_nbt` subset matching and combined ingredients.
- **Off-hand tactical slot:** grenades, drones and FPV remotes go in the off-hand and trigger on right-click; the off-hand stack no longer draws the gun model or third-person effects, with local throttling to avoid main-hand fire crosstalk.
- **Quartermaster trader NPC:** vanilla trading chain reused; sellable stock (guns / ammo / attachments) is config-driven; dedicated officer uniform; damage immunity narrowed to direct bullet damage.
- **Display case / wall rack / statue target:** lockable, connectable display cases with 3D in-case gun display; racks support store/retrieve, rotation, dyeing and dye recipes; statues, targets and target carts use built-in 3D models with orientation.
- **Attachment variants & slot adapters:** selectable in the refit screen; exclusive-replacement and melee effect chains connected.
- **Multi-scope magnification & rangefinding:** cycle power with the scroll wheel or bound key (default `N`); rangefinder shows distance text and drop prediction; lens masking, outline distance field and heat-source masking subsystems wired in.
- **Mob AI & elites:** shooter mobs survive with movement; regular soldiers fire semi-auto, special forces full-auto, routed to fire-rate multipliers; elites get damage reduction, armor, headshot cap and tiered explosion resistance in config.
- **Ballistics & hit feedback:** bullet gravity and drag feed attachment properties with clamping; hit sounds, bullet holes and debris particles (configurable count) wired in; muzzle flash, smoke, flash-face rendering, attachment suppression and hand lighting in place.
- **Chunk loader / storage / compatibility:** panel toggles entity activation or chunk-only loading and shows active tier and covered chunk count; ammo depot block storage and handheld chest tiers; loot injection foundation; OBJ parse tolerance and high-version display-field compatibility fallback.

## Known Issues (being addressed)

- **Scope leftovers:** most scopes render correctly on ADS; when hip-firing (not aiming), the lens still has perspective misalignment and the reticle does not follow the scope yet — limited by the 1.12.2 legacy pipeline, pending a renderer rewrite. Actinium is a standalone alternative rendering backend (GL3.3 / FFP emulation), **not** an OptiFine compatibility patch; it may ease some black screens. Do **not** run it together with BetterFPS.
- **Interaction key no response:** the workbench interaction bound to the O key shows no regression in static checks; awaiting in-game profiling or a rebind retest.
- **Audio encoding to check:** 382 tracks flagged INCOMPATIBLE, pending review to tell Opus/MP3 misjudgment from actual file corruption; Cleanroom / newer-Java silence and a few mismatched sounds are still being followed up.
- **UGC model/texture chain:** the four UGC items (melee / throwable / consumable / detonator) still await real-machine verification of their gun-pack model/texture resolution; if a startup reports a missing model/texture, more will be added. With no pack data, skeleton items intentionally do not appear in the creative tab.
- **UGC third-person playback TODO:** grenade cook / throw / interrupt, melee swing pose and eat/drink playback are still pending; a few parsed fields (e.g. `screen_shake_*`) are not consumed by entity behavior yet. See the [gun-pack authoring guide](https://github.com/wssessapple-ux/TACZ-Legacy-Community-Port/blob/master/docs/GUNPACK_AUTHORING.md).
- **Hip-fire body orientation:** the scope body should follow its own direction instead of the crosshair view direction — pending.
- **Mob gun spawn:** natural spawn / spawn egg / drop config still to be added.
- **Performance:** some scenes still see lower FPS / higher memory; ongoing optimization.

## Dependencies

**Required (missing = crash)**

- **MixinBooter** 10.7 — core library that loads Mixin on 1.12.2.
- **Forgelin-Continuous** ≥ 2.3.0.0 — Kotlin runtime for this mod.

**Optional enhancement**

- **JEI** (recommended, 4.16.x all compatible): view guns, ammo and workbench recipes in-game.
- **Lumenized / GregTech**: optional first-person bloom bridge; it only loads when the matching addon is present, and a bare install does not load it or crash.

## Gun packs & compatibility

- Drop third-party gun packs into the `tacz/` folder (unpacked folder or `.zip`); use `/tacz pack list` in-game to confirm they are loaded.
- This port accepts **1.12.2-structured** gun-pack resources only (folder / `.zip`).
- It is **not compatible** with standalone mod addons built for the official TACZ on 1.20.1 / 1.21.1 (JARs installed in `mods/`, with items registered in-code). Those span a different MC version and asset pipeline and can't be loaded by this 1.12.2 build.

## Feedback

- Bug reports: open an Issue on the [GitHub repo](https://github.com/wssessapple-ux/TACZ-Legacy-Community-Port) with game logs, version info and reproduction steps.
- Install / config / how-to questions: use GitHub Discussions.
- Private or conduct matters: taczlegacy@163.com.
- Issues inherited from upstream TaCZ should not be reported to the upstream repository.

## Credits

- **Hikari_Nova / KasumiNova (TaCZ Team):** original source code and assets.
- **wssessapple-ux:** 1.12.2 port, build and maintenance.
- **笨狐狸:** Chief QA and extreme stress testing; located many low-level state-machine exploits.
- **lac114514:** high-quality early Issues covering mag capacity, reload logic and third-person rendering.
- **zsjs110110-cpu:** PlayerAnimator 1.12.2 reverse port (MIT), bundled inside this mod.
- **Greenball233:** `partial_nbt` subset matching and combined ingredient (`AnyIngredient`).
- **羽毛球awa:** optic ocular rendering, multipart invulnerability frames, bullet speed, recipe NBT compat and interaction-key issues.
- **BH_wueif:** design reference for Mixin fixes and recoil.
- **DragoWolfHunter:** bullet gravity anomaly report, helped locate physics parameters.
- **aefawgawga:** repeated third-person feedback that laid the groundwork for third-person animation.

## License

Ported from the TaCZ source to 1.12.2 under the upstream **GPL-3.0**; the port code, fixes and compatibility layers are also GPL-3.0. Upstream art assets (textures, models, animations, sounds, icons) remain **CC BY-NC-ND 4.0** — attributed, non-commercial, no derivative redistribution. Original assets authored by the maintainer are copyright-retained. External gun packs in the `tacz/` folder belong to their respective authors.
