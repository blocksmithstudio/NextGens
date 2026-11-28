# Changelog

## 1.3.7 — Unreleased

[+] Added ItemsAdder custom-block generators: a generator can now use a real ItemsAdder custom block via the new `custom-block: "namespace:id"` generator key (see `docs/itemsadder.md`). Placing, upgrading, chunk-load restore, breaking, pickup and GUI buttons all keep the custom block instead of resetting it to its vanilla base material. Requires ItemsAdder 4; generators without `custom-block` are unchanged.
[+] Fixed loading on 1.21.
[+] Fixed errors when disabling the plugin.
[+] Fixed update checks continuing after shutdown.
[+] Generator auto-sell now applies the player's sell multiplier and configured multiplier cap.

## 1.3.6 — Released

Previous release; its approved customer-facing release notes remain in the published update history.
