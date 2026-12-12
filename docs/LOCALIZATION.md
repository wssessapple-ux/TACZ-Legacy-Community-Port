# Localization Guide

TACZ-Legacy pulls every player-facing string from language files. Adding or finishing a language **does not require any code change** — it is one plain text file, submitted through a Pull Request.

- **Mod:** unofficial 1.12.2 Forge port of TaCZ
- **License:** GPL-3.0
- **Language files:** `src/main/resources/assets/tacz/lang/`
- **Baseline:** `en_us.lang` has **484 keys** and is the source of truth.

## Stage 1 language overhaul

The localization was reworked in a first pass. The legacy locale files predated the newest content, so each partial language was missing the same set of newly added keys (advancements, GUI labels, tooltips, messages, creative tabs, items, blocks, entities, HUD entries, config and slot-adapter strings).

- Missing keys were back-filled and verified against the English baseline: full coverage, placeholder/color-code consistency, no empty values for the back-filled entries.
- **20 languages are now complete at 484 keys** (see table below); every shipped locale reaches full baseline coverage.
- A second pass will polish leftover English values and empty legacy slots; a third pass will add brand-new languages.

## How it works

The game loads `lang/<locale>.lang` based on the player's selected game language. A line looks like this:

```
tooltip.tacz.chunk_loader.desc=Keeps surrounding chunks loaded so remote devices and farms keep running
```

- The part **before** `=` is the translation key — **never change it**.
- The part **after** `=` is the translated text — this is what you edit.
- On 1.12.2 only the **`.lang`** files are loaded. The `.json` files in the same folder are kept for the next-gen port and are **not read by this version** — do not edit them for 1.12.2.

## Rules

1. **Keep keys untouched.** Copy the key exactly, including dots and capitalization.
2. **Keep formatting codes.** Leave `§` color codes (e.g. `§a`, `§7`, `§c`) exactly where they are.
3. **Keep placeholders.** Leave `%s`, `%d` (and their order) unchanged; they are filled in by the game.
4. **Match the English file 1:1.** Do not add or remove lines. If a key has no translation yet, copy it from `en_us.lang` first, then translate the value.
5. **Do not translate proper names.** Mod names, item IDs, gun names that are already brand names, and command names stay as-is.
6. **Encoding:** files are UTF-8 without BOM, one `key=value` per line, CRLF line endings, `#` starts a comment.

## Current status

Baseline: `en_us.lang` = **484 keys**. "Missing" = keys present in the baseline but absent in this file.

| Locale | Language | File | Keys | Missing | Status |
|---|---|---|---:|---:|---|
| `en_us` | English (US) | `en_us.lang` | 484 | 0 | Complete (reference) |
| `zh_cn` | Chinese (Simplified) | `zh_cn.lang` | 484 | 0 | Complete |
| `zh_tw` | Chinese (Traditional) | `zh_tw.lang` | 484 | 0 | Complete |
| `de_de` | German | `de_de.lang` | 484 | 0 | Complete |
| `fr_fr` | French | `fr_fr.lang` | 484 | 0 | Complete |
| `es_es` | Spanish | `es_es.lang` | 484 | 0 | Complete |
| `pt_br` | Portuguese (Brazil) | `pt_br.lang` | 484 | 0 | Complete |
| `it_it` | Italian | `it_it.lang` | 484 | 0 | Complete |
| `ru_ru` | Russian | `ru_ru.lang` | 484 | 0 | Complete |
| `uk_ua` | Ukrainian | `uk_ua.lang` | 484 | 0 | Complete |
| `pl_pl` | Polish | `pl_pl.lang` | 484 | 0 | Complete |
| `id_id` | Indonesian | `id_id.lang` | 484 | 0 | Complete |
| `ja_jp` | Japanese | `ja_jp.lang` | 484 | 0 | Complete |
| `ko_kr` | Korean | `ko_kr.lang` | 484 | 0 | Complete |
| `ca_es` | Catalan | `ca_es.lang` | 484 | 0 | Complete |
| `da_dk` | Danish | `da_dk.lang` | 484 | 0 | Complete |
| `eu_es` | Basque | `eu_es.lang` | 484 | 0 | Complete |
| `th_th` | Thai | `th_th.lang` | 484 | 0 | Complete |
| `tr_tr` | Turkish | `tr_tr.lang` | 484 | 0 | Complete, legacy extra keys |
| `vi_vn` | Vietnamese | `vi_vn.lang` | 484 | 0 | Complete |

> Some complete files still contain a few leftover English or empty legacy values; these are tracked for the polish pass (Stage 2) and do not count as missing keys.

### What the missing keys are

The partial locale files predate the newest content. The missing keys fall into these groups:

- **advancement（56）**：成就物品名、描述与触发提示。
- **gui（36）**：枪匠台 / 改装台 / 弹药库等 GUI 标签、按钮、过滤副标题。
- **tooltip（26）**：枪械 / 配件 / 弹药 / 方块悬浮提示。
- **message（19）**：聊天栏提示、锁定 / 取消 / 错误维度等消息。
- **itemGroup / item / block / tile / entity / hud / config / slot_adapter / key（69）**：创造栏、物品、方块、实体、HUD、配置与适配器说明文案。

When finishing a file, copy these keys from `en_us.lang` and translate them.

## Roadmap

- **Stage 1 — Back-fill missing keys (done):** restore full 484-key coverage for the languages above; verify placeholders, color codes and coverage.
- **Stage 2 — Polish leftover copy:** replace values still identical to English, fill empty slots, align terminology across languages.
- **Stage 3 — New languages:** add fully translated locales (planned: Arabic, Hindi, Malay, Dutch), copied from `en_us.lang` as a 484-key template.

## Contributing

### Finish an existing language

1. Fork the repository.
2. Open your language file in `src/main/resources/assets/tacz/lang/`.
3. Compare it against `en_us.lang` (the source of truth, 484 keys):
   - Fill in any missing keys.
   - Replace values that are still English with your translation.
   - Fix empty values.
4. Open a Pull Request. In the description, say which language you worked on.

### Add a new language

1. Fork the repository.
2. Copy `en_us.lang` to `<locale>.lang` using the Minecraft locale code (see table below).
3. Translate every value after `=`.
4. Open a Pull Request.

### Locale codes

| Code | Language | Code | Language |
|---|---|---|---|
| `en_us` | English (US) | `ko_kr` | Korean |
| `zh_cn` | Chinese (Simplified) | `pl_pl` | Polish |
| `zh_tw` | Chinese (Traditional) | `pt_br` | Portuguese (Brazil) |
| `ca_es` | Catalan | `ru_ru` | Russian |
| `da_dk` | Danish | `th_th` | Thai |
| `de_de` | German | `tr_tr` | Turkish |
| `es_es` | Spanish | `uk_ua` | Ukrainian |
| `eu_es` | Basque | `vi_vn` | Vietnamese |
| `fr_fr` | French | `id_id` | Indonesian |
| `it_it` | Italian | `ja_jp` | Japanese |

Other standard Minecraft locale codes are welcome as well.

## Credit

Contributors are credited in the README and release notes. If you translate a language, include your GitHub username in the Pull Request description so it can be listed.

## Questions

Open an issue on the repository or leave a comment on CurseForge.
