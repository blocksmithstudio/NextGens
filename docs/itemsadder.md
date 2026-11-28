# ItemsAdder custom-block generators

NextGens can use an ItemsAdder custom block as a generator's block, so the
generator players place, see in the world, and pick back up is your custom
block instead of a vanilla block.

This replaces the old behaviour where a generator was always a vanilla
`Material`: previously the plugin repeatedly reset the placed block with
`block.setType(generator.item().getType())`, which would have overwritten an
ItemsAdder block with its plain vanilla base material. All block
set/match/remove paths now go through one helper that places, checks, and
removes the ItemsAdder custom block instead.

Background: the original request was PR #2 ("ItemsAdder", by Starfruit2210,
opened 24 Jan 2025, closed 30 Jan 2025). It contained no commits and no code,
and nothing from it survived into master — this is the first implementation.

## Requirements

- ItemsAdder 4 installed and enabled (the plugin is already listed as a
  `softdepend` in `plugin.yml`, so NextGens loads after it).
- The custom block must be a real ItemsAdder custom **block**, not furniture.
  Furniture is not supported.
- NextGens is compiled against the ItemsAdder 4 API
  (`beer.devs:itemsadder-api:4.0.17`, `provided` scope in `pom.xml`). It is
  not bundled in the jar; the ItemsAdder plugin itself must be installed on
  the server.

## Configuration

Add one key to a generator definition, at the generator root (next to
`display-name` / `interval`):

```yaml
ruby_generator:
  display-name: "#C0392B&lRuby Generator"
  interval: 20
  # The ItemsAdder custom block, in "namespace:id" format.
  custom-block: "my_pack:ruby_ore"
  corrupted:
    enabled: true
    cost: 12.5
    chance: 0.25
  upgrade:
    next-generator: "null"
    upgrade-cost: 50
  upgrade-requirements: [ ]
  item:
    material: NOTE_BLOCK
    display-name: "#C0392B&lRuby Generator"
    enchantments: [ ]
    flags: [ ]
    custom-model-data: 0
    lore:
      - "&8Purchasable Generator"
      - "&7&oPlace down to activate the generator"
  drops:
    '0':
      chance: 100
      sell-value: 8
      commands: [ ]
      item:
        material: DIAMOND
        display-name: "&e&lDiamond &a(/sell for money)"
        enchantments: [ ]
        flags: [ ]
        custom-model-data: 0
        lore:
          - "&8Generator Drop Level 1"
```

A full commented example is at the bottom of `generators_example.yml`.

Notes on the config:

- `custom-block` is optional. Generators without it behave exactly as before.
- The `item:` section is still required. Its `material` is only the
  fallback icon material used by GUIs (use the custom block's base material,
  usually `NOTE_BLOCK`, so the icon looks right). Its `display-name` and
  `lore` are copied onto the ItemsAdder item; `item-model` is ignored for
  custom-block generators because ItemsAdder supplies the model.
- If `custom-block` is set but ItemsAdder is not installed/enabled, or the
  id is not a registered ItemsAdder block, that generator is **skipped**
  with a warning in the log — it is not loaded as a vanilla placeholder.
  Fix the id or install ItemsAdder, then `/nextgens reload`.
- ItemsAdder loads its data asynchronously, so a generator can be skipped at
  startup if ItemsAdder has not finished loading yet. NextGens reloads its
  generator definitions automatically when ItemsAdder fires
  `ItemsAdderLoadDataEvent` (startup and `/ia reload`).

## How it works

- **Giving / shop / refund:** the generator item is the ItemsAdder custom
  block item, with only the NextGens generator id stamped on it. It is
  cloned directly instead of being rebuilt through the vanilla item builder,
  so the ItemsAdder identity is preserved.
- **Placing:** the block is placed through `CustomBlock.place(...)`. A
  one-tick re-check after placement makes sure the correct custom block is
  present even if ItemsAdder placed it after NextGens' place listener ran.
- **Upgrades, chunk loads and `force-update-blocks`:** restoring a
  generator's block re-places the custom block instead of calling
  `setType(...)` with the vanilla material. If the correct custom block is
  already there, nothing is done.
- **Breaking / pickup:** breaking an ItemsAdder block fires ItemsAdder's
  `CustomBlockBreakEvent` instead of the vanilla `BlockBreakEvent`, so
  NextGens handles that event: it cancels ItemsAdder's own loot drop and
  performs the normal pickup (ownership/corruption checks, refund or
  drop-on-break) itself. Pickup via `/nextgens pickup`, the view GUI, and
  island kick/ban removal also clear the custom block, including its
  ItemsAdder region data, so it cannot reappear later.
- **Fix / upgrade GUIs:** the display button is built from the real
  custom-block item, so it keeps the custom texture. The GUI's
  `custom-model-data` value is not applied to it.

## Out of scope

- **Drops** are unchanged: they are built with the vanilla item builder
  (vanilla materials, `head:` textures, etc.), so an ItemsAdder item cannot
  currently be used as a generator drop. Use a drop `commands:` entry
  (for example `/ia give ...`) if you need to hand out a custom item.
- **Worth / sell values** for the generator item itself are based on its
  vanilla base material, as before; custom-item worth entries are matched
  against vanilla-built items.
- **Upgrading between a vanilla generator and a custom-block generator**
  works through the normal upgrade path (the block is re-placed), but
  mixing the two in one upgrade chain has not been tested live.

## Limitations / untested live behaviour

- **No live Minecraft test was performed** for this change: it was
  compile-verified only (see the commit message / PR description). The
  following need a real server with ItemsAdder 4 before this is considered
  proven:
  - placing a custom-block generator and confirming it stays a custom
    block after a server restart, a chunk unload/reload, an upgrade, and
    a drop tick with `force-update-blocks: true`;
  - breaking it with `animation-break: true` (the default is `false`) and
    confirming exactly one generator item is returned and no ItemsAdder
    loot drops;
  - breaking it with `animation-break: false` (left-click pickup mode);
  - `/ia reload` while generators are placed, and a corrupted generator
    being fixed.
- Only ItemsAdder 4 was targeted. ItemsAdder 3 uses the older JitPack API
  (`com.github.LoneDev6:api-itemsadder`); the region-cleanup fallback in
  the code tolerates its absence, but the plugin is compiled against the
  ItemsAdder 4 API and has not been tested against ItemsAdder 3.
