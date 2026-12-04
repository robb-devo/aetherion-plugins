# Props round, 2026-12-04 (throwaway, never merged)

The prop list of the new Mining Isle with its own mine props (pit lamps 8451/8452, station bell 8453), built
from `main` 7e52bf51. The isle's chunks did not change, so there are no region files here.

    python3 swap.py --world <main world> --stage <this folder> --backup <new backup folder> --decor-only
    python3 swap.py --world <main world> --stage <this folder> --backup <new backup folder> --decor-only --apply
    python3 swap.py --world <main world> --backup <that backup folder> --rollback

`swap.py` is the one from `main` (it has `--decor-only`). Core reads `decor.json` only when it starts, so the
server restarts once. The models come with the served pack built from `main`.
