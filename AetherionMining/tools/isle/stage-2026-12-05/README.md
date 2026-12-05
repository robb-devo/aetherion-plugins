# Polish round, 2026-12-05 (throwaway, never merged)

The stage of the Mining Isle after the polish from Robb's first walk (PR #309): the 400 chunks of the isle, the
prop list (422 props: the sheave, the hoist rope and every lamp as a prop), the config sections written from the
isle's marks. Built from the branch of PR #309 with `pillar.py --export`, `places.py`, `export.py`;
`swap_selftest.py` passed on it.

    python3 swap.py --world <main world> --stage <this folder> --backup <new backup folder>            # dry run
    python3 swap.py --world <main world> --stage <this folder> --backup <new backup folder> --apply
    python3 swap.py --world <main world> --backup <that backup folder> --rollback

    python3 apply_config.py <live AetherionMining/config.yml> config/mining-config.yml --dry
    python3 apply_config.py <live AetherionMining/config.yml> config/mining-config.yml

Run `swap.py` as the server's own user, with the server stopped. The data pack is already in the world (round
`isleswap`), so no `--datapack`. The live `lullveins.yml` does not change (the long ride needs no key: the plugin
finds the shaft under the pad). Expected change of the live `config.yml`: one anchor in `mine-isle-districts`, and
`mine-scenes.crew.hale` (the jar's defaults would add that one by themselves).

The pack has to be the one built from `main` after the merge (five new models, 8454 to 8458), and the Mining jar
the one from `main` (mmo-t, mmo-r, mmo-c, mmo-m), in the same round.
