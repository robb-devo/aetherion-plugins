"""Floor 3, the Throne of Ashes: rooms, part small (the floor has no SMALL class: here go the Herald's Court, the arena and the Crown Vault). See floor3.py (the floor's story, look and the room list PLAN)
and f3_kit.py (the theme F3 and every helper)."""
import math

import numpy as np

import core
import kit
import f3_kit as k3
from f3_kit import F3
from kit import stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn
